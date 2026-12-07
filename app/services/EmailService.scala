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

import config.Constants.*
import connectors.{EmailConnector, EmailSent}
import models.{OrganisationOrIndividual, UserAnswers}
import pages.combined.OrganisationOrIndividualPage
import pages.individual.*
import pages.organisation.*
import play.api.Logging
import uk.gov.hmrc.http.HeaderCarrier

import javax.inject.{Inject, Singleton}
import scala.concurrent.{ExecutionContext, Future}

@Singleton
class EmailService @Inject() (
    emailConnector: EmailConnector
)(implicit ec: ExecutionContext)
    extends Logging {

  case class Recipient(name: String, email: String)

  def sendRcaspAddedEmail(userAnswers: UserAnswers, rcaspName: String, rcaspId: String)(implicit
      hc: HeaderCarrier
  ): Future[Unit] =
    getContacts(userAnswers) match {
      case Some(contacts) =>
        sendEmails(contacts, rcaspName, rcaspId, carfRcaspAddedTemplateId)
      case None           =>
        Future.successful(
          logger.warn(s"[EmailService][sendRcaspRemovedEmail] Failed to send emails for rcasp added confirmation")
        )
    }

  def sendRcaspUpdatedEmail(userAnswers: UserAnswers, rcaspName: String, rcaspId: String)(implicit
      hc: HeaderCarrier
  ): Future[Unit] =
    getContacts(userAnswers) match {
      case Some(contacts) =>
        sendEmails(contacts, rcaspName, rcaspId, carfRcaspUpdatedTemplateId)
      case None           =>
        Future.successful(
          logger.warn(s"[EmailService][sendRcaspRemovedEmail] Failed to send emails for rcasp updated confirmation")
        )
    }

  def sendRcaspRemovedEmail(userAnswers: UserAnswers, rcaspName: String, rcaspId: String)(implicit
      hc: HeaderCarrier
  ): Future[Unit] =
    getContacts(userAnswers) match {
      case Some(contacts) =>
        sendEmails(contacts, rcaspName, rcaspId, carfRcaspRemovedTemplateId)
      case None           =>
        Future.successful(
          logger.warn(s"[EmailService][sendRcaspRemovedEmail] Failed to send emails for rcasp removed confirmation")
        )
    }

  private def sendEmails(
      recipients: List[Recipient],
      rcaspName: String,
      rcaspId: String,
      templateId: String
  )(implicit
      hc: HeaderCarrier
  ): Future[Unit] =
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
            s"[EmailService][sendRcaspRemovedEmail] Failed to send $failureCount out of ${statuses.length} rcasp management confirmation email(s)"
          )
        }

        logger.info(
          s"[EmailService][sendRcaspRemovedEmail] Successfully sent $successCount out of ${statuses.length} rcasp management confirmation email(s)"
        )
      }

  private def getContacts(userAnswers: UserAnswers): Option[List[Recipient]] =
    userAnswers.get(OrganisationOrIndividualPage) match {
      case Some(value) =>
        value match {
          case OrganisationOrIndividual.Organisation =>
            for {
              firstName  <- userAnswers.get(OrganisationFirstContactNamePage)
              firstEmail <- userAnswers.get(OrganisationFirstContactEmailPage)
            } yield {
              val firstContact = Recipient(firstName, firstEmail)

              val secondContactOpt = for {
                hasSecond   <- userAnswers.get(OrganisationHaveSecondContactPage)
                if hasSecond
                secondName  <- userAnswers.get(OrganisationSecondContactNamePage)
                secondEmail <- userAnswers.get(OrganisationSecondContactEmailPage)
              } yield Recipient(secondName, secondEmail)

              List(firstContact) ++ secondContactOpt
            }
          case OrganisationOrIndividual.Individual   =>
            for {
              name  <- userAnswers.get(IndividualNamePage)
              email <- userAnswers.get(IndividualEmailPage)
            } yield List(Recipient(name.fullName, email))
        }
      case None        => None
    }

}
