/*
 * Copyright 2026 HM Revenue & Customs
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package services

import connectors.{EmailConnector, EmailSent}
import models.responses.DisplaySubscriptionResponse
import play.api.Logging
import uk.gov.hmrc.http.HeaderCarrier

import javax.inject.{Inject, Singleton}
import scala.concurrent.{ExecutionContext, Future}

@Singleton
class EmailService @Inject() (
    emailConnector: EmailConnector,
    accountService: AccountService
)(implicit ec: ExecutionContext)
    extends Logging {

  private case class Recipient(name: String, email: String)

  def sendEmails(
      carfId: String,
      rcaspName: String,
      rcaspId: String,
      templateId: String
  )(implicit
      hc: HeaderCarrier
  ): Future[Unit] =
    getContacts(carfId).flatMap {
      case Some(recipients) =>
        Future
          .traverse(recipients) { recipient =>
            val params = Map(
              "contactName" -> recipient.name,
              "rcaspName"   -> rcaspName,
              "rcaspId"     -> rcaspId
            )
            emailConnector.sendEmail(recipient.email, templateId, params)
          }
          .map { statuses =>
            val successCount = statuses.count(_ == EmailSent)
            val failureCount = statuses.length - successCount

            if (failureCount > 0) {
              logger.warn(
                s"[EmailService][sendEmails] Failed to send $failureCount out of ${statuses.length} rcasp management confirmation email(s)"
              )
            }

            logger.info(
              s"[EmailService][sendEmails] Successfully sent $successCount out of ${statuses.length} rcasp management confirmation email(s)"
            )
          }
      case None             =>
        Future.successful(
          logger.warn(s"[EmailService][sendEmails] Failed to send emails for rcasp management")
        )
    }

  private def getContacts(carfId: String)(implicit
      hc: HeaderCarrier
  ): Future[Option[List[Recipient]]] =
    accountService.getDisplaySubscription(carfId).value.flatMap {
      case Right(displaySubscriptionResponse: DisplaySubscriptionResponse) =>
        displaySubscriptionResponse.hasOrganisationContactDetailsMaybe match {
          case Some(true)  =>
            Future.successful(for {
              firstName <- displaySubscriptionResponse.success.carfSubscriptionDetails.primaryContact.contactName
            } yield {
              val firstContact =
                Recipient(firstName, displaySubscriptionResponse.success.carfSubscriptionDetails.primaryContact.email)

              val secondContactOpt = for {
                secondContact <- displaySubscriptionResponse.success.carfSubscriptionDetails.secondaryContact
                secondName    <- secondContact.contactName
              } yield Recipient(secondName, secondContact.email)

              List(firstContact) ++ secondContactOpt
            })
          case Some(false) =>
            Future.successful(
              for {
                name <- displaySubscriptionResponse.success.carfSubscriptionDetails.primaryContact.contactName
              } yield List(
                Recipient(name, displaySubscriptionResponse.success.carfSubscriptionDetails.primaryContact.email)
              )
            )
          case None        =>
            logger
              .info("[EmailService][getContacts] Failed to retrieve contact details from displaySubscriptionResponse")
            Future.successful(None)
        }
      case _                                                               =>
        logger
          .info("[EmailService][getContacts] Error retrieving displaySubscriptionResponse")
        Future.successful(None)
    }
}
