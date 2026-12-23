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

package controllers.changeDetails

import base.SpecBase
import config.Constants.carfRcaspUpdatedTemplateId
import controllers.actions.*
import models.UserAnswers
import models.errors.ApiError.InternalServerError
import org.mockito.ArgumentMatchers.{any, eq as eqTo}
import org.mockito.Mockito.{times, verify, when}
import pages.SubmissionSucceededPage
import pages.changeDetails.ChangeRcaspCachedDetails
import pages.organisation.{OverwritableOrganisationName, ReportForRegisteredBusinessPage}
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
import utils.{DetailsHelper, RegisteredBusinessDetailsHelper}
import views.html.changeDetails.RegisteredBusinessChangeDetailsView

import scala.concurrent.Future

class RegisteredBusinessChangeDetailsControllerSpec extends SpecBase {

  private val testCompleteUserAnswers = emptyUserAnswers
    .withPage(ReportForRegisteredBusinessPage, true)
    .withPage(ChangeRcaspCachedDetails, organisationRcaspDetailsViewUpdate)
    .withPage(OverwritableOrganisationName, testOrgName)

  lazy val changeDetailsRoute: String =
    controllers.changeDetails.routes.RegisteredBusinessChangeDetailsController.onPageLoad(rcaspId).url

  "RegisteredBusinessChangeDetails Controller" - {
    "onPageLoad" - {
      "must return OK and the correct view for a GET when all required questions have been answered" in new Setup(
        testCompleteUserAnswers
      ) {
        when(mockDetailsHelper.haveAnswersChangedFromApi(eqTo(testCompleteUserAnswers))).thenReturn(Some(false))

        when(
          mockRegisteredBusinessDetailsHelper
            .getRegisteredBusinessSection(eqTo(testCompleteUserAnswers), eqTo(true))(any())
        ).thenReturn(Some(testSection))

        val request                                   = FakeRequest(GET, changeDetailsRoute)
        val view: RegisteredBusinessChangeDetailsView =
          application.injector.instanceOf[RegisteredBusinessChangeDetailsView]
        val result: Future[Result]                    = route(application, request).value

        status(result)          mustEqual OK
        contentAsString(result) mustEqual view(testSection, rcaspId, hasDataChanged = false)(
          request,
          messages(application)
        ).toString
      }

      "must redirect to information is missing page for a GET when a section is none (answers missing)" in new Setup(
        testCompleteUserAnswers
      ) {
        when(mockDetailsHelper.haveAnswersChangedFromApi(eqTo(testCompleteUserAnswers))).thenReturn(Some(false))

        when(
          mockRegisteredBusinessDetailsHelper
            .getRegisteredBusinessSection(eqTo(testCompleteUserAnswers), eqTo(true))(any())
        ).thenReturn(None)

        val request                = FakeRequest(GET, changeDetailsRoute)
        val result: Future[Result] = route(application, request).value

        status(result)                 mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual controllers.routes.InformationMissingController.onPageLoad().url
      }

      "must redirect to information is missing page for a GET when haveAnswersChangedFromApi returns None (answers missing)" in new Setup(
        testCompleteUserAnswers
      ) {
        when(mockDetailsHelper.haveAnswersChangedFromApi(eqTo(testCompleteUserAnswers))).thenReturn(None)

        when(
          mockRegisteredBusinessDetailsHelper
            .getRegisteredBusinessSection(eqTo(testCompleteUserAnswers), eqTo(true))(any())
        ).thenReturn(Some(testSection))

        val request                = FakeRequest(GET, changeDetailsRoute)
        val result: Future[Result] = route(application, request).value

        status(result)                 mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual controllers.routes.InformationMissingController.onPageLoad().url
      }

      "must redirect to information is missing page for a GET when ChangeRcaspCachedDetails is missing" in new Setup(
        emptyUserAnswers
      ) {
        val request                = FakeRequest(GET, changeDetailsRoute)
        val result: Future[Result] = route(application, request).value

        status(result)                 mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual
          controllers.routes.InformationMissingController.onPageLoad().url
      }

      "must redirect to information is missing page for a GET when ChangeRcaspCachedDetails contains the wrong RCASPID" in new Setup(
        emptyUserAnswers.withPage(ChangeRcaspCachedDetails, organisationRcaspDetailsViewUpdate.copy(RCASPID = "other"))
      ) {
        val request                = FakeRequest(GET, changeDetailsRoute)
        val result: Future[Result] = route(application, request).value

        status(result)                 mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual
          controllers.routes.InformationMissingController.onPageLoad().url
      }

      "must redirect to Journey Recovery for a GET if no existing data is found" in {
        val application = applicationBuilder(userAnswers = None).build()
        running(application) {
          val request = FakeRequest(GET, changeDetailsRoute)
          val result  = route(application, request).value

          status(result)                 mustEqual SEE_OTHER
          redirectLocation(result).value mustEqual controllers.routes.JourneyRecoveryController.onPageLoad().url
        }
      }

      "must redirect to the page unavailable placeholder for a GET when submission has already succeeded" in {
        val userAnswers = emptyUserAnswers.withPage(SubmissionSucceededPage, true)

        val application = new GuiceApplicationBuilder()
          .overrides(
            bind[DataRequiredAction].to[DataRequiredActionImpl],
            bind[IdentifierAction]
              .toInstance(new FakeIdentifierAction(injectedParsers, AffinityGroup.Individual, None)),
            bind[DataRetrievalAction].toInstance(new FakeDataRetrievalActionProvider(Some(userAnswers))),
            bind[SessionRepository].toInstance(mockSessionRepository)
          )
          .build()

        running(application) {
          val request = FakeRequest(GET, changeDetailsRoute)
          val result  = route(application, request).value

          status(result)                 mustEqual SEE_OTHER
          redirectLocation(result).value mustEqual controllers.routes.PageUnavailableController.onPageLoad().url
        }
      }
    }

    "onSubmit" - {
      "must audit, send emails and set the SubmissionSucceededPage flag as true and redirect to the details updated page if submission is successful" in new Setup(
        testCompleteUserAnswers
      ) {
        when(
          mockRcaspService
            .updateRegisteredBusinessRcasp(eqTo(testCarfId), eqTo(testUtr), eqTo(testCompleteUserAnswers))(any(), any())
        )
          .thenReturn(ResultT.fromValue(updateDeleteRcaspResponse))
        when(mockSessionRepository.set(any())) thenReturn Future.successful(true)
        when(mockAuditService.auditChangeRcasp(eqTo(testCompleteUserAnswers))(any())).thenReturn(ResultT.fromValue(()))
        when(
          mockEmailService
            .sendEmails(eqTo(testCarfId), eqTo(testOrgName), eqTo(rcaspId), eqTo(carfRcaspUpdatedTemplateId))(any())
        ).thenReturn(Future.successful {})

        val request                = FakeRequest(POST, changeDetailsRoute)
        val result: Future[Result] = route(application, request).value

        status(result)                 mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual
          controllers.changeDetails.routes.RcaspUpdatedConfirmationController.onPageLoad().url

        verify(mockRcaspService, times(1))
          .updateRegisteredBusinessRcasp(eqTo(testCarfId), eqTo(testUtr), eqTo(testCompleteUserAnswers))(any(), any())
        verify(mockAuditService, times(1)).auditChangeRcasp(eqTo(testCompleteUserAnswers))(any())
        verify(mockEmailService, times(1))
          .sendEmails(eqTo(testCarfId), eqTo(testOrgName), eqTo(rcaspId), eqTo(carfRcaspUpdatedTemplateId))(any())
        verify(mockSessionRepository, times(1)).set(
          eqTo(testCompleteUserAnswers.withPage(SubmissionSucceededPage, true))
        )
      }

      "when the email service call returns an error the request should still be successful" in new Setup(
        testCompleteUserAnswers
      ) {
        when(mockRcaspService.updateRegisteredBusinessRcasp(any(), any(), eqTo(testCompleteUserAnswers))(any(), any()))
          .thenReturn(ResultT.fromValue(updateDeleteRcaspResponse))
        when(mockSessionRepository.set(any())) thenReturn Future.successful(true)
        when(mockAuditService.auditChangeRcasp(any())(any())).thenReturn(ResultT.fromValue(()))
        when(
          mockEmailService
            .sendEmails(eqTo(testCarfId), eqTo(testOrgName), eqTo(rcaspId), eqTo(carfRcaspUpdatedTemplateId))(any())
        )
          .thenReturn(Future.failed(new InternalError("boom")))

        val request                = FakeRequest(POST, changeDetailsRoute)
        val result: Future[Result] = route(application, request).value

        status(result)                 mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual
          controllers.changeDetails.routes.RcaspUpdatedConfirmationController.onPageLoad().url

        verify(mockRcaspService, times(1))
          .updateRegisteredBusinessRcasp(any(), any(), eqTo(testCompleteUserAnswers))(any(), any())
        verify(mockAuditService, times(1)).auditChangeRcasp(any())(any())
        verify(mockEmailService, times(1))
          .sendEmails(eqTo(testCarfId), eqTo(testOrgName), eqTo(rcaspId), eqTo(carfRcaspUpdatedTemplateId))(any())
        verify(mockSessionRepository, times(1)).set(
          eqTo(testCompleteUserAnswers.withPage(SubmissionSucceededPage, true))
        )
      }

      "when no RCASP name can be retrieved from user answers the email service should not be called but request should still be successful" in new Setup(
        testCompleteUserAnswers.withoutPage(OverwritableOrganisationName)
      ) {
        when(
          mockRcaspService
            .updateRegisteredBusinessRcasp(
              any(),
              any(),
              eqTo(testCompleteUserAnswers.withoutPage(OverwritableOrganisationName))
            )(any(), any())
        )
          .thenReturn(ResultT.fromValue(updateDeleteRcaspResponse))
        when(mockSessionRepository.set(any())) thenReturn Future.successful(true)
        when(mockAuditService.auditChangeRcasp(any())(any())).thenReturn(ResultT.fromValue(()))

        val request                = FakeRequest(POST, changeDetailsRoute)
        val result: Future[Result] = route(application, request).value

        status(result)                 mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual
          controllers.changeDetails.routes.RcaspUpdatedConfirmationController.onPageLoad().url

        verify(mockRcaspService, times(1))
          .updateRegisteredBusinessRcasp(
            any(),
            any(),
            eqTo(testCompleteUserAnswers.withoutPage(OverwritableOrganisationName))
          )(any(), any())
        verify(mockAuditService, times(1)).auditChangeRcasp(any())(any())
        verify(mockEmailService, times(0)).sendEmails(any(), any(), any(), any())(any())
        verify(mockSessionRepository, times(1)).set(
          eqTo(
            testCompleteUserAnswers.withPage(SubmissionSucceededPage, true).withoutPage(OverwritableOrganisationName)
          )
        )
      }

      "when the audit service call returns an error the request should still be successful" in new Setup(
        testCompleteUserAnswers
      ) {
        when(
          mockRcaspService
            .updateRegisteredBusinessRcasp(eqTo(testCarfId), eqTo(testUtr), eqTo(testCompleteUserAnswers))(any(), any())
        )
          .thenReturn(ResultT.fromValue(updateDeleteRcaspResponse))
        when(mockSessionRepository.set(any())) thenReturn Future.successful(true)
        when(mockAuditService.auditChangeRcasp(eqTo(testCompleteUserAnswers))(any()))
          .thenReturn(ResultT.fromValue(InternalServerError))
        when(
          mockEmailService
            .sendEmails(eqTo(testCarfId), eqTo(testOrgName), eqTo(rcaspId), eqTo(carfRcaspUpdatedTemplateId))(any())
        ).thenReturn(Future.successful {})

        val request                = FakeRequest(POST, changeDetailsRoute)
        val result: Future[Result] = route(application, request).value

        status(result)                 mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual
          controllers.changeDetails.routes.RcaspUpdatedConfirmationController.onPageLoad().url

        verify(mockRcaspService, times(1))
          .updateRegisteredBusinessRcasp(eqTo(testCarfId), eqTo(testUtr), eqTo(testCompleteUserAnswers))(any(), any())
        verify(mockAuditService, times(1)).auditChangeRcasp(eqTo(testCompleteUserAnswers))(any())
        verify(mockEmailService, times(1))
          .sendEmails(eqTo(testCarfId), eqTo(testOrgName), eqTo(rcaspId), eqTo(carfRcaspUpdatedTemplateId))(any())
        verify(mockSessionRepository, times(1)).set(
          eqTo(testCompleteUserAnswers.withPage(SubmissionSucceededPage, true))
        )
      }

      "must redirect to Journey Recovery if submission failed" in new Setup(testCompleteUserAnswers) {
        when(
          mockRcaspService
            .updateRegisteredBusinessRcasp(eqTo(testCarfId), eqTo(testUtr), eqTo(testCompleteUserAnswers))(any(), any())
        )
          .thenReturn(ResultT.fromError(InternalServerError))

        val request                = FakeRequest(POST, changeDetailsRoute)
        val result: Future[Result] = route(application, request).value

        status(result)                 mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual controllers.routes.JourneyRecoveryController.onPageLoad().url

        verify(mockRcaspService, times(1))
          .updateRegisteredBusinessRcasp(eqTo(testCarfId), eqTo(testUtr), eqTo(testCompleteUserAnswers))(any(), any())
        verify(mockSessionRepository, times(0)).set(any())
      }

      "must redirect to Journey Recovery if CT UTR is not found in the request" in new Setup(
        testCompleteUserAnswers,
        requestUtr = None
      ) {
        val request                = FakeRequest(POST, changeDetailsRoute)
        val result: Future[Result] = route(application, request).value

        status(result)                 mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual controllers.routes.JourneyRecoveryController.onPageLoad().url
      }

      "must redirect to Journey Recovery for a POST if no existing data is found" in {
        val application = applicationBuilder(userAnswers = None).build()
        running(application) {
          val request = FakeRequest(POST, changeDetailsRoute)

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
              .toInstance(new FakeIdentifierAction(injectedParsers, AffinityGroup.Individual, None)),
            bind[DataRetrievalAction].toInstance(new FakeDataRetrievalActionProvider(Some(userAnswers))),
            bind[SessionRepository].toInstance(mockSessionRepository)
          )
          .build()

        running(application) {
          val request = FakeRequest(POST, changeDetailsRoute)
          val result  = route(application, request).value

          status(result)                 mustEqual SEE_OTHER
          redirectLocation(result).value mustEqual controllers.routes.PageUnavailableController.onPageLoad().url
        }
      }
    }
  }

  class Setup(userAnswers: UserAnswers, requestUtr: Option[String] = Some(testUtr.uniqueTaxPayerReference)) {
    final val mockDetailsHelper                   = mock[DetailsHelper]
    final val mockRegisteredBusinessDetailsHelper = mock[RegisteredBusinessDetailsHelper]
    final val mockRcaspService                    = mock[RcaspSubmissionService]
    final val mockAuditService                    = mock[AuditService]
    final val mockEmailService                    = mock[EmailService]

    val application: Application =
      applicationBuilder(userAnswers = Some(userAnswers), requestUtr = requestUtr)
        .overrides(
          bind[DetailsHelper].toInstance(mockDetailsHelper),
          bind[RegisteredBusinessDetailsHelper].toInstance(mockRegisteredBusinessDetailsHelper),
          bind[RcaspSubmissionService].toInstance(mockRcaspService),
          bind[AuditService].toInstance(mockAuditService),
          bind[EmailService].toInstance(mockEmailService)
        )
        .build()
  }
}
