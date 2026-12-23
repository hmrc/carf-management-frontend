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

package controllers.organisation

import base.SpecBase
import config.Constants.carfRcaspAddedTemplateId
import controllers.actions.*
import models.UserAnswers
import models.errors.ApiError.InternalServerError
import org.mockito.ArgumentMatchers.{any, eq as eqTo}
import org.mockito.Mockito.{times, verify, when}
import pages.changeDetails.ChangeRcaspCachedDetails
import pages.organisation.{OverwritableOrganisationName, ReportForRegisteredBusinessPage}
import pages.{RcaspIdPage, SubmissionSucceededPage}
import play.api.Application
import play.api.inject.bind
import play.api.inject.guice.GuiceApplicationBuilder
import play.api.mvc.Result
import play.api.test.FakeRequest
import play.api.test.Helpers.*
import repositories.SessionRepository
import services.{AuditService, EmailService, RcaspSubmissionService}
import types.ResultT
import uk.gov.hmrc.auth.core.AffinityGroup
import utils.RegisteredBusinessDetailsHelper
import views.html.organisation.RegisteredBusinessCheckDetailsView

import scala.concurrent.Future

class RegisteredBusinessCheckDetailsControllerSpec extends SpecBase {

  lazy val cdRoute: String = controllers.organisation.routes.RegisteredBusinessCheckDetailsController.onPageLoad.url

  "RegisteredBusinessCheckDetailsController" - {

    "onPageLoad" - {

      "must return OK and the correct view for a GET when all answers are present" in new Setup(
        emptyUserAnswers
          .withPage(ReportForRegisteredBusinessPage, true)
          .withPage(OverwritableOrganisationName, "Test Business Ltd")
      ) {
        when(
          mockHelper.getRegisteredBusinessSection(
            eqTo(
              emptyUserAnswers
                .withPage(ReportForRegisteredBusinessPage, true)
                .withPage(OverwritableOrganisationName, "Test Business Ltd")
            ),
            eqTo(false)
          )(any())
        )
          .thenReturn(Some(testSection))

        val request                                  = FakeRequest(GET, cdRoute)
        val view: RegisteredBusinessCheckDetailsView =
          application.injector.instanceOf[RegisteredBusinessCheckDetailsView]
        val result: Future[Result]                   = route(application, request).value

        status(result)          mustEqual OK
        contentAsString(result) mustEqual view(testSection, "Test Business Ltd")(
          request,
          messages(application)
        ).toString
      }

      "must redirect to InformationMissing when section is None" in new Setup(
        emptyUserAnswers
          .withPage(ReportForRegisteredBusinessPage, true)
          .withPage(OverwritableOrganisationName, "Test Business Ltd")
      ) {
        when(mockHelper.getRegisteredBusinessSection(eqTo(userAnswers), eqTo(false))(any())).thenReturn(None)

        val request                = FakeRequest(GET, cdRoute)
        val result: Future[Result] = route(application, request).value

        status(result)                 mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual controllers.routes.InformationMissingController.onPageLoad().url
      }

      "must redirect to InformationMissing when OverwritableOrganisationName is missing" in new Setup(
        emptyUserAnswers.withPage(ReportForRegisteredBusinessPage, true)
      ) {
        val request                = FakeRequest(GET, cdRoute)
        val result: Future[Result] = route(application, request).value

        status(result)                 mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual controllers.routes.InformationMissingController.onPageLoad().url
      }

      "must redirect to InformationMissing when ReportForRegisteredBusiness is false" in new Setup(
        emptyUserAnswers.withPage(ReportForRegisteredBusinessPage, false)
      ) {
        val request                = FakeRequest(GET, cdRoute)
        val result: Future[Result] = route(application, request).value

        status(result)                 mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual controllers.routes.InformationMissingController.onPageLoad().url
      }

      "must redirect to InformationMissing when ReportForRegisteredBusiness is None" in new Setup(
        emptyUserAnswers.withPage(OverwritableOrganisationName, "Test Business Ltd")
      ) {
        val request                = FakeRequest(GET, cdRoute)
        val result: Future[Result] = route(application, request).value

        status(result)                 mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual controllers.routes.InformationMissingController.onPageLoad().url
      }

      "must redirect to Journey Recovery for a GET when ChangeRcaspCachedDetails is populated" in new Setup(
        emptyUserAnswers
          .withPage(ReportForRegisteredBusinessPage, true)
          .withPage(OverwritableOrganisationName, "Test Business Ltd")
          .withPage(ChangeRcaspCachedDetails, organisationRcaspDetailsViewUpdate.copy(IsRCASPUser = true))
      ) {
        val request                = FakeRequest(GET, cdRoute)
        val result: Future[Result] = route(application, request).value

        status(result)                 mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual controllers.routes.JourneyRecoveryController.onPageLoad().url
      }

      "must redirect to Journey Recovery for a GET if no existing data is found" in {
        val application = applicationBuilder(userAnswers = None).build()

        running(application) {
          val request = FakeRequest(GET, cdRoute)
          val result  = route(application, request).value

          status(result)                 mustEqual SEE_OTHER
          redirectLocation(result).value mustEqual controllers.routes.JourneyRecoveryController.onPageLoad().url
        }
      }
    }

    "onSubmit" - {
      "must send audit and emails, and set the SubmissionSucceededPage flag as true redirect to the RCASP added page if submission is successful" in new Setup(
        emptyUserAnswers.withPage(OverwritableOrganisationName, testOrgName)
      ) {
        when(
          mockRcaspSubmissionService.createRegisteredBusinessRcasp(
            eqTo(testCarfId),
            eqTo(testUtr),
            eqTo(userAnswers)
          )(any(), any())
        )
          .thenReturn(ResultT.fromValue(createRcaspResponse))
        when(
          mockSessionRepository.set(
            eqTo(
              emptyUserAnswers
                .withPage(RcaspIdPage, rcaspId)
                .withPage(SubmissionSucceededPage, true)
                .withPage(OverwritableOrganisationName, testOrgName)
            )
          )
        ) thenReturn Future.successful(true)
        when(mockAuditService.auditAddRcasp(eqTo(userAnswers))(any())).thenReturn(ResultT.fromValue(()))
        when(
          mockEmailService.sendEmails(
            eqTo(testCarfId),
            eqTo(testOrgName),
            eqTo(rcaspId),
            eqTo(carfRcaspAddedTemplateId)
          )(any())
        ).thenReturn(Future.successful {})

        val request                = FakeRequest(POST, cdRoute)
        val result: Future[Result] = route(application, request).value

        status(result)                 mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual controllers.routes.RcaspAddedConfirmationController.onPageLoad().url

        verify(mockRcaspSubmissionService, times(1)).createRegisteredBusinessRcasp(
          eqTo(testCarfId),
          eqTo(testUtr),
          eqTo(userAnswers)
        )(any(), any())
        verify(mockAuditService, times(1)).auditAddRcasp(eqTo(userAnswers))(any())
        verify(mockEmailService, times(1)).sendEmails(
          eqTo(testCarfId),
          eqTo(testOrgName),
          eqTo(rcaspId),
          eqTo(carfRcaspAddedTemplateId)
        )(any())
        verify(mockSessionRepository, times(1)).set(
          eqTo(
            emptyUserAnswers
              .withPage(RcaspIdPage, rcaspId)
              .withPage(SubmissionSucceededPage, true)
              .withPage(OverwritableOrganisationName, testOrgName)
          )
        )
      }

      "when the email service call returns an error the request should still be successful" in new Setup(
        emptyUserAnswers.withPage(OverwritableOrganisationName, testOrgName)
      ) {
        when(
          mockRcaspSubmissionService.createRegisteredBusinessRcasp(
            eqTo(testCarfId),
            eqTo(testUtr),
            eqTo(userAnswers)
          )(any(), any())
        )
          .thenReturn(ResultT.fromValue(createRcaspResponse))
        when(
          mockSessionRepository.set(
            eqTo(
              emptyUserAnswers
                .withPage(RcaspIdPage, rcaspId)
                .withPage(SubmissionSucceededPage, true)
                .withPage(OverwritableOrganisationName, testOrgName)
            )
          )
        ) thenReturn Future.successful(true)
        when(mockAuditService.auditAddRcasp(eqTo(userAnswers))(any()))
          .thenReturn(ResultT.fromValue(()))
        when(
          mockEmailService.sendEmails(
            eqTo(testCarfId),
            eqTo(testOrgName),
            eqTo(rcaspId),
            eqTo(carfRcaspAddedTemplateId)
          )(any())
        ).thenReturn(Future.failed(InternalError("bang")))

        val request                = FakeRequest(POST, cdRoute)
        val result: Future[Result] = route(application, request).value

        status(result)                 mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual controllers.routes.RcaspAddedConfirmationController.onPageLoad().url

        verify(mockRcaspSubmissionService, times(1)).createRegisteredBusinessRcasp(
          eqTo(testCarfId),
          eqTo(testUtr),
          eqTo(userAnswers)
        )(any(), any())
        verify(mockAuditService, times(1)).auditAddRcasp(eqTo(userAnswers))(any())
        verify(mockEmailService, times(1)).sendEmails(
          eqTo(testCarfId),
          eqTo(testOrgName),
          eqTo(rcaspId),
          eqTo(carfRcaspAddedTemplateId)
        )(any())
        verify(mockSessionRepository, times(1)).set(
          eqTo(
            emptyUserAnswers
              .withPage(RcaspIdPage, rcaspId)
              .withPage(SubmissionSucceededPage, true)
              .withPage(OverwritableOrganisationName, testOrgName)
          )
        )
      }

      "when the RCASP name cannot be found the email service should not be called but the request should still be successful" in new Setup(
        emptyUserAnswers
      ) {
        when(
          mockRcaspSubmissionService.createRegisteredBusinessRcasp(
            eqTo(testCarfId),
            eqTo(testUtr),
            eqTo(userAnswers)
          )(any(), any())
        )
          .thenReturn(ResultT.fromValue(createRcaspResponse))
        when(
          mockSessionRepository.set(
            eqTo(
              emptyUserAnswers
                .withPage(RcaspIdPage, rcaspId)
                .withPage(SubmissionSucceededPage, true)
            )
          )
        ) thenReturn Future.successful(true)
        when(mockAuditService.auditAddRcasp(eqTo(userAnswers))(any())).thenReturn(ResultT.fromValue(()))

        val request                = FakeRequest(POST, cdRoute)
        val result: Future[Result] = route(application, request).value

        status(result)                 mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual controllers.routes.RcaspAddedConfirmationController.onPageLoad().url

        verify(mockRcaspSubmissionService, times(1)).createRegisteredBusinessRcasp(
          eqTo(testCarfId),
          eqTo(testUtr),
          eqTo(userAnswers)
        )(any(), any())
        verify(mockAuditService, times(1)).auditAddRcasp(eqTo(userAnswers))(any())
        verify(mockEmailService, times(0)).sendEmails(any(), any(), any(), any())(any())
        verify(mockSessionRepository, times(1)).set(
          eqTo(
            emptyUserAnswers
              .withPage(RcaspIdPage, rcaspId)
              .withPage(SubmissionSucceededPage, true)
          )
        )
      }

      "when the audit service call returns an error the request should still be successful" in new Setup(
        emptyUserAnswers.withPage(OverwritableOrganisationName, testOrgName)
      ) {
        when(
          mockRcaspSubmissionService.createRegisteredBusinessRcasp(
            eqTo(testCarfId),
            eqTo(testUtr),
            eqTo(userAnswers)
          )(any(), any())
        )
          .thenReturn(ResultT.fromValue(createRcaspResponse))
        when(
          mockSessionRepository.set(
            eqTo(
              emptyUserAnswers
                .withPage(RcaspIdPage, rcaspId)
                .withPage(SubmissionSucceededPage, true)
                .withPage(OverwritableOrganisationName, testOrgName)
            )
          )
        ) thenReturn Future.successful(true)
        when(mockAuditService.auditAddRcasp(eqTo(userAnswers))(any()))
          .thenReturn(ResultT.fromError(InternalServerError))
        when(
          mockEmailService.sendEmails(
            eqTo(testCarfId),
            eqTo(testOrgName),
            eqTo(rcaspId),
            eqTo(carfRcaspAddedTemplateId)
          )(any())
        ).thenReturn(Future.successful {})

        val request                = FakeRequest(POST, cdRoute)
        val result: Future[Result] = route(application, request).value

        status(result)                 mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual controllers.routes.RcaspAddedConfirmationController.onPageLoad().url

        verify(mockRcaspSubmissionService, times(1)).createRegisteredBusinessRcasp(
          eqTo(testCarfId),
          eqTo(testUtr),
          eqTo(userAnswers)
        )(any(), any())
        verify(mockAuditService, times(1)).auditAddRcasp(eqTo(userAnswers))(any())
        verify(mockEmailService, times(1)).sendEmails(
          eqTo(testCarfId),
          eqTo(testOrgName),
          eqTo(rcaspId),
          eqTo(carfRcaspAddedTemplateId)
        )(any())
        verify(mockSessionRepository, times(1)).set(
          eqTo(
            emptyUserAnswers
              .withPage(RcaspIdPage, rcaspId)
              .withPage(SubmissionSucceededPage, true)
              .withPage(OverwritableOrganisationName, testOrgName)
          )
        )
      }

      "must redirect to Journey Recovery if submission failed" in new Setup(emptyUserAnswers) {
        when(
          mockRcaspSubmissionService.createRegisteredBusinessRcasp(
            eqTo(testCarfId),
            eqTo(testUtr),
            eqTo(userAnswers)
          )(any(), any())
        )
          .thenReturn(ResultT.fromError(InternalServerError))

        val request                = FakeRequest(POST, cdRoute)
        val result: Future[Result] = route(application, request).value

        status(result)                 mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual controllers.routes.JourneyRecoveryController.onPageLoad().url

        verify(mockRcaspSubmissionService, times(1)).createRegisteredBusinessRcasp(
          eqTo(testCarfId),
          eqTo(testUtr),
          eqTo(userAnswers)
        )(any(), any())
        verify(mockSessionRepository, times(0)).set(eqTo(userAnswers))
      }

      "must redirect to Journey Recovery if CT UTR is not found in the request" in new Setup(
        emptyUserAnswers,
        requestUtr = None
      ) {
        val request                = FakeRequest(POST, cdRoute)
        val result: Future[Result] = route(application, request).value

        status(result)                 mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual controllers.routes.JourneyRecoveryController.onPageLoad().url
      }

      "must redirect to Journey Recovery for a POST if no existing data is found" in {
        val application = applicationBuilder(userAnswers = None).build()

        running(application) {
          val request = FakeRequest(POST, cdRoute)

          val result = route(application, request).value

          status(result)                 mustEqual SEE_OTHER
          redirectLocation(result).value mustEqual controllers.routes.JourneyRecoveryController.onPageLoad().url
        }
      }

      "must redirect to the page unavailable placeholder for a POST when submission has already succeeded" in {
        val userAnswers = emptyUserAnswers.withPage(SubmissionSucceededPage, true)

        val application = new GuiceApplicationBuilder()
          .overrides(
            bind[DataRequiredAction].to[DataRequiredActionImpl],
            bind[IdentifierAction]
              .toInstance(
                new FakeIdentifierAction(
                  injectedParsers,
                  AffinityGroup.Organisation,
                  Some(testUtr.uniqueTaxPayerReference)
                )
              ),
            bind[DataRetrievalAction].toInstance(new FakeDataRetrievalActionProvider(Some(userAnswers))),
            bind[SessionRepository].toInstance(mockSessionRepository)
          )
          .build()

        running(application) {
          val request = FakeRequest(POST, cdRoute)
          val result  = route(application, request).value

          status(result)                 mustEqual SEE_OTHER
          redirectLocation(result).value mustEqual controllers.routes.PageUnavailableController.onPageLoad().url
        }
      }
    }
  }

  class Setup(val userAnswers: UserAnswers, requestUtr: Option[String] = Some(testUtr.uniqueTaxPayerReference)) {
    final val mockHelper: RegisteredBusinessDetailsHelper        = mock[RegisteredBusinessDetailsHelper]
    final val mockRcaspSubmissionService: RcaspSubmissionService = mock[RcaspSubmissionService]
    final val mockAuditService: AuditService                     = mock[AuditService]
    final val mockEmailService: EmailService                     = mock[EmailService]

    val application: Application =
      applicationBuilder(userAnswers = Some(userAnswers), requestUtr = requestUtr)
        .overrides(
          bind[RegisteredBusinessDetailsHelper].toInstance(mockHelper),
          bind[RcaspSubmissionService].toInstance(mockRcaspSubmissionService),
          bind[AuditService].toInstance(mockAuditService),
          bind[EmailService].toInstance(mockEmailService)
        )
        .build()
  }
}
