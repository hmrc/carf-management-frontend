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
import models.OrganisationOrIndividual
import org.mockito.Mockito.*
import org.mockito.ArgumentMatchers.{any, eq as meq}
import org.mockito.Mockito.reset
import pages.combined.OrganisationOrIndividualPage
import pages.individual.*
import pages.organisation.*
import uk.gov.hmrc.http.HeaderCarrier

import scala.concurrent.{ExecutionContext, Future}

class EmailServiceSpec extends SpecBase {

  private val mockEmailConnector = mock[EmailConnector]
  private val service            = new EmailService(mockEmailConnector)

  override implicit val hc: HeaderCarrier = HeaderCarrier()

  override def beforeEach(): Unit = {
    reset(mockEmailConnector)
    super.beforeEach()
  }

  "EmailService" - {

    "sendRcaspAddedEmail" - {

      "Organisation" - {

        "must successfully send email for a single contact" in {
          val userAnswers = emptyUserAnswers
            .withPage(OrganisationOrIndividualPage, OrganisationOrIndividual.Organisation)
            .withPage(OrganisationFirstContactNamePage, testName)
            .withPage(OrganisationFirstContactEmailPage, testEmail)
            .withPage(OrganisationHaveSecondContactPage, false)

          val expectedParams = Map(
            "contactName" -> testName,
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

          val result = service.sendRcaspAddedEmail(userAnswers, testTradingName, rcaspId)

          whenReady(result) { _ =>
            verify(mockEmailConnector, times(1)).sendEmail(
              meq(testEmail),
              meq(carfRcaspAddedTemplateId),
              meq(expectedParams)
            )(any[HeaderCarrier](), any[ExecutionContext]())
          }

        }

        "must successfully send emails for multiple contacts" in {
          val userAnswers = emptyUserAnswers
            .withPage(OrganisationOrIndividualPage, OrganisationOrIndividual.Organisation)
            .withPage(OrganisationFirstContactNamePage, testName)
            .withPage(OrganisationFirstContactEmailPage, testEmail)
            .withPage(OrganisationHaveSecondContactPage, true)
            .withPage(OrganisationSecondContactNamePage, testNameAlt)
            .withPage(OrganisationSecondContactEmailPage, testEmailAlt)

          val expectedParams1 = Map(
            "contactName" -> testName,
            "rcaspName"   -> testTradingName,
            "rcaspId"     -> rcaspId
          )

          val expectedParams2 = Map(
            "contactName" -> testNameAlt,
            "rcaspName"   -> testTradingName,
            "rcaspId"     -> rcaspId
          )

          when(
            mockEmailConnector.sendEmail(
              meq(testEmail),
              meq(carfRcaspAddedTemplateId),
              meq(expectedParams1)
            )(any[HeaderCarrier](), any[ExecutionContext]())
          ).thenReturn(Future.successful(EmailSent))

          when(
            mockEmailConnector.sendEmail(
              meq(testEmailAlt),
              meq(carfRcaspAddedTemplateId),
              meq(expectedParams2)
            )(any[HeaderCarrier](), any[ExecutionContext]())
          ).thenReturn(Future.successful(EmailSent))

          val result = service.sendRcaspAddedEmail(userAnswers, testTradingName, rcaspId)

          whenReady(result) { _ =>
            verify(mockEmailConnector, times(1)).sendEmail(
              meq(testEmail),
              meq(carfRcaspAddedTemplateId),
              meq(expectedParams1)
            )(any[HeaderCarrier](), any[ExecutionContext]())
          }

          whenReady(result) { _ =>
            verify(mockEmailConnector, times(1)).sendEmail(
              meq(testEmailAlt),
              meq(carfRcaspAddedTemplateId),
              meq(expectedParams2)
            )(any[HeaderCarrier](), any[ExecutionContext]())
          }

        }

      }

      "must successfully send email for individual contact" in {
        val userAnswers = emptyUserAnswers
          .withPage(OrganisationOrIndividualPage, OrganisationOrIndividual.Individual)
          .withPage(IndividualNamePage, testIndividualName)
          .withPage(IndividualEmailPage, testEmail)

        val expectedParams = Map(
          "contactName" -> testIndividualName.fullName,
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

        val result = service.sendRcaspAddedEmail(userAnswers, testTradingName, rcaspId)

        whenReady(result) { _ =>
          verify(mockEmailConnector, times(1)).sendEmail(
            meq(testEmail),
            meq(carfRcaspAddedTemplateId),
            meq(expectedParams)
          )(any[HeaderCarrier](), any[ExecutionContext]())
        }

      }

      "must handle empty contact list without sending emails" in {
        val result = service.sendRcaspAddedEmail(emptyUserAnswers, testName, rcaspId)

        whenReady(result) { _ =>
          verify(mockEmailConnector, never()).sendEmail(
            any[String](),
            any[String](),
            any[Map[String, String]]()
          )(any[HeaderCarrier](), any[ExecutionContext]())
        }
      }
    }

    "sendRcaspUpdatedEmail" - {

      "Organisation" - {

        "must successfully send email for a single contact" in {
          val userAnswers = emptyUserAnswers
            .withPage(OrganisationOrIndividualPage, OrganisationOrIndividual.Organisation)
            .withPage(OrganisationFirstContactNamePage, testName)
            .withPage(OrganisationFirstContactEmailPage, testEmail)
            .withPage(OrganisationHaveSecondContactPage, false)

          val expectedParams = Map(
            "contactName" -> testName,
            "rcaspName"   -> testTradingName,
            "rcaspId"     -> rcaspId
          )

          when(
            mockEmailConnector.sendEmail(
              meq(testEmail),
              meq(carfRcaspUpdatedTemplateId),
              meq(expectedParams)
            )(any[HeaderCarrier](), any[ExecutionContext]())
          ).thenReturn(Future.successful(EmailSent))

          val result = service.sendRcaspUpdatedEmail(userAnswers, testTradingName, rcaspId)

          whenReady(result) { _ =>
            verify(mockEmailConnector, times(1)).sendEmail(
              meq(testEmail),
              meq(carfRcaspUpdatedTemplateId),
              meq(expectedParams)
            )(any[HeaderCarrier](), any[ExecutionContext]())
          }

        }

        "must successfully send emails for multiple contacts" in {
          val userAnswers = emptyUserAnswers
            .withPage(OrganisationOrIndividualPage, OrganisationOrIndividual.Organisation)
            .withPage(OrganisationFirstContactNamePage, testName)
            .withPage(OrganisationFirstContactEmailPage, testEmail)
            .withPage(OrganisationHaveSecondContactPage, true)
            .withPage(OrganisationSecondContactNamePage, testNameAlt)
            .withPage(OrganisationSecondContactEmailPage, testEmailAlt)

          val expectedParams1 = Map(
            "contactName" -> testName,
            "rcaspName"   -> testTradingName,
            "rcaspId"     -> rcaspId
          )

          val expectedParams2 = Map(
            "contactName" -> testNameAlt,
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

          val result = service.sendRcaspUpdatedEmail(userAnswers, testTradingName, rcaspId)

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
        val userAnswers = emptyUserAnswers
          .withPage(OrganisationOrIndividualPage, OrganisationOrIndividual.Individual)
          .withPage(IndividualNamePage, testIndividualName)
          .withPage(IndividualEmailPage, testEmail)

        val expectedParams = Map(
          "contactName" -> testIndividualName.fullName,
          "rcaspName"   -> testTradingName,
          "rcaspId"     -> rcaspId
        )

        when(
          mockEmailConnector.sendEmail(
            meq(testEmail),
            meq(carfRcaspUpdatedTemplateId),
            meq(expectedParams)
          )(any[HeaderCarrier](), any[ExecutionContext]())
        ).thenReturn(Future.successful(EmailSent))

        val result = service.sendRcaspUpdatedEmail(userAnswers, testTradingName, rcaspId)

        whenReady(result) { _ =>
          verify(mockEmailConnector, times(1)).sendEmail(
            meq(testEmail),
            meq(carfRcaspUpdatedTemplateId),
            meq(expectedParams)
          )(any[HeaderCarrier](), any[ExecutionContext]())
        }

      }

      "must handle empty contact list without sending emails" in {
        val result = service.sendRcaspUpdatedEmail(emptyUserAnswers, testName, rcaspId)

        whenReady(result) { _ =>
          verify(mockEmailConnector, never()).sendEmail(
            any[String](),
            any[String](),
            any[Map[String, String]]()
          )(any[HeaderCarrier](), any[ExecutionContext]())
        }
      }

    }

    "sendRcaspRemovedEmail" - {

      "Organisation" - {

        "must successfully send email for a single contact" in {
          val userAnswers = emptyUserAnswers
            .withPage(OrganisationOrIndividualPage, OrganisationOrIndividual.Organisation)
            .withPage(OrganisationFirstContactNamePage, testName)
            .withPage(OrganisationFirstContactEmailPage, testEmail)
            .withPage(OrganisationHaveSecondContactPage, false)

          val expectedParams = Map(
            "contactName" -> testName,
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

          val result = service.sendRcaspRemovedEmail(userAnswers, testTradingName, rcaspId)

          whenReady(result) { _ =>
            verify(mockEmailConnector, times(1)).sendEmail(
              meq(testEmail),
              meq(carfRcaspRemovedTemplateId),
              meq(expectedParams)
            )(any[HeaderCarrier](), any[ExecutionContext]())
          }

        }

        "must successfully send emails for multiple contacts" in {
          val userAnswers = emptyUserAnswers
            .withPage(OrganisationOrIndividualPage, OrganisationOrIndividual.Organisation)
            .withPage(OrganisationFirstContactNamePage, testName)
            .withPage(OrganisationFirstContactEmailPage, testEmail)
            .withPage(OrganisationHaveSecondContactPage, true)
            .withPage(OrganisationSecondContactNamePage, testNameAlt)
            .withPage(OrganisationSecondContactEmailPage, testEmailAlt)

          val expectedParams1 = Map(
            "contactName" -> testName,
            "rcaspName"   -> testTradingName,
            "rcaspId"     -> rcaspId
          )

          val expectedParams2 = Map(
            "contactName" -> testNameAlt,
            "rcaspName"   -> testTradingName,
            "rcaspId"     -> rcaspId
          )

          when(
            mockEmailConnector.sendEmail(
              meq(testEmail),
              meq(carfRcaspRemovedTemplateId),
              meq(expectedParams1)
            )(any[HeaderCarrier](), any[ExecutionContext]())
          ).thenReturn(Future.successful(EmailSent))

          when(
            mockEmailConnector.sendEmail(
              meq(testEmailAlt),
              meq(carfRcaspRemovedTemplateId),
              meq(expectedParams2)
            )(any[HeaderCarrier](), any[ExecutionContext]())
          ).thenReturn(Future.successful(EmailSent))

          val result = service.sendRcaspRemovedEmail(userAnswers, testTradingName, rcaspId)

          whenReady(result) { _ =>
            verify(mockEmailConnector, times(1)).sendEmail(
              meq(testEmail),
              meq(carfRcaspRemovedTemplateId),
              meq(expectedParams1)
            )(any[HeaderCarrier](), any[ExecutionContext]())
          }

          whenReady(result) { _ =>
            verify(mockEmailConnector, times(1)).sendEmail(
              meq(testEmailAlt),
              meq(carfRcaspRemovedTemplateId),
              meq(expectedParams2)
            )(any[HeaderCarrier](), any[ExecutionContext]())
          }

        }

      }

      "must successfully send email for individual contact" in {
        val userAnswers = emptyUserAnswers
          .withPage(OrganisationOrIndividualPage, OrganisationOrIndividual.Individual)
          .withPage(IndividualNamePage, testIndividualName)
          .withPage(IndividualEmailPage, testEmail)

        val expectedParams = Map(
          "contactName" -> testIndividualName.fullName,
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

        val result = service.sendRcaspRemovedEmail(userAnswers, testTradingName, rcaspId)

        whenReady(result) { _ =>
          verify(mockEmailConnector, times(1)).sendEmail(
            meq(testEmail),
            meq(carfRcaspRemovedTemplateId),
            meq(expectedParams)
          )(any[HeaderCarrier](), any[ExecutionContext]())
        }

      }

      "must handle empty contact list without sending emails" in {
        val result = service.sendRcaspRemovedEmail(emptyUserAnswers, testName, rcaspId)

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
