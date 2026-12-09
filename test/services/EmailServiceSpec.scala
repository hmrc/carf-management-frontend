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

import base.SpecBase
import config.Constants.{carfRcaspAddedTemplateId, carfRcaspRemovedTemplateId, carfRcaspUpdatedTemplateId}
import connectors.{EmailConnector, EmailSent}
import models.errors.ApiError.InternalServerError
import org.mockito.ArgumentMatchers.{any, eq as meq}
import org.mockito.Mockito.*
import types.ResultT
import uk.gov.hmrc.http.HeaderCarrier

import scala.concurrent.{ExecutionContext, Future}

class EmailServiceSpec extends SpecBase {

  private val mockEmailConnector = mock[EmailConnector]
  private val mockAccountService = mock[AccountService]
  private val service            = new EmailService(mockEmailConnector, mockAccountService)

  override implicit val hc: HeaderCarrier = HeaderCarrier()

  override def beforeEach(): Unit = {
    reset(mockEmailConnector)
    reset(mockAccountService)
    super.beforeEach()
  }

  "EmailService" - {

    "sendEmails" - {

      "Organisation" - {

        "must successfully send email for a single contact" in {

          val expectedParams = Map(
            "contactName" -> "Bobby",
            "rcaspName"   -> testTradingName,
            "rcaspId"     -> rcaspId
          )

          when(
            mockEmailConnector.sendEmail(
              meq(testEmail),
              meq(carfRcaspAddedTemplateId),
              meq(expectedParams)
            )(any[HeaderCarrier](), any[ExecutionContext]())
          ).thenReturn(Future.successful(EmailSent))

          when(mockAccountService.getDisplaySubscription(carfId))
            .thenReturn(ResultT.fromValue(testOrganisationDisplaySubscriptionResponse(Some(testTradingName))))

          val result = service.sendEmails(carfId, testTradingName, rcaspId, carfRcaspAddedTemplateId)

          whenReady(result) { _ =>
            verify(mockEmailConnector, times(1)).sendEmail(
              meq(testEmail),
              meq(carfRcaspAddedTemplateId),
              meq(expectedParams)
            )(any[HeaderCarrier](), any[ExecutionContext]())
          }

        }

        "must successfully send emails for multiple contacts" in {

          val expectedParams1 = Map(
            "contactName" -> "Bobby",
            "rcaspName"   -> testTradingName,
            "rcaspId"     -> rcaspId
          )

          val expectedParams2 = Map(
            "contactName" -> "Robby",
            "rcaspName"   -> testTradingName,
            "rcaspId"     -> rcaspId
          )

          when(
            mockEmailConnector.sendEmail(
              meq(testEmail),
              meq(carfRcaspUpdatedTemplateId),
              meq(expectedParams1)
            )(any[HeaderCarrier](), any[ExecutionContext]())
          ).thenReturn(Future.successful(EmailSent))

          when(
            mockEmailConnector.sendEmail(
              meq(testEmailAlt),
              meq(carfRcaspUpdatedTemplateId),
              meq(expectedParams2)
            )(any[HeaderCarrier](), any[ExecutionContext]())
          ).thenReturn(Future.successful(EmailSent))

          when(mockAccountService.getDisplaySubscription(carfId))
            .thenReturn(
              ResultT.fromValue(testOrganisationTwoContactsDisplaySubscriptionResponse(Some(testTradingName)))
            )

          val result = service.sendEmails(carfId, testTradingName, rcaspId, carfRcaspUpdatedTemplateId)

          whenReady(result) { _ =>
            verify(mockEmailConnector, times(1)).sendEmail(
              meq(testEmail),
              meq(carfRcaspUpdatedTemplateId),
              meq(expectedParams1)
            )(any[HeaderCarrier](), any[ExecutionContext]())
          }

          whenReady(result) { _ =>
            verify(mockEmailConnector, times(1)).sendEmail(
              meq(testEmailAlt),
              meq(carfRcaspUpdatedTemplateId),
              meq(expectedParams2)
            )(any[HeaderCarrier](), any[ExecutionContext]())
          }

        }

      }

      "must successfully send email for individual contact" in {
        val expectedParams = Map(
          "contactName" -> "Joe Smith",
          "rcaspName"   -> testTradingName,
          "rcaspId"     -> rcaspId
        )

        when(
          mockEmailConnector.sendEmail(
            meq(testEmail),
            meq(carfRcaspRemovedTemplateId),
            meq(expectedParams)
          )(any[HeaderCarrier](), any[ExecutionContext]())
        ).thenReturn(Future.successful(EmailSent))

        when(mockAccountService.getDisplaySubscription(carfId))
          .thenReturn(ResultT.fromValue(testIndividualDisplaySubscriptionResponse))

        val result = service.sendEmails(carfId, testTradingName, rcaspId, carfRcaspRemovedTemplateId)

        whenReady(result) { _ =>
          verify(mockEmailConnector, times(1)).sendEmail(
            meq(testEmail),
            meq(carfRcaspRemovedTemplateId),
            meq(expectedParams)
          )(any[HeaderCarrier](), any[ExecutionContext]())
        }

      }

      "must handle empty contact list without sending emails" in {
        when(mockAccountService.getDisplaySubscription(carfId))
          .thenReturn(ResultT.fromError(InternalServerError))

        val result = service.sendEmails(carfId, testName, rcaspId, carfRcaspAddedTemplateId)

        whenReady(result) { _ =>
          verify(mockEmailConnector, never()).sendEmail(
            any[String](),
            any[String](),
            any[Map[String, String]]()
          )(any[HeaderCarrier](), any[ExecutionContext]())
        }
      }

    }

  }

}
