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

package controllers.home

import base.SpecBase
import config.FrontendAppConfig
import connectors.SubmissionDetailsConnector
import models.errors.ApiError.InternalServerError
import models.{UserAnswers, UserBusinessSubscriptionData}
import org.mockito.ArgumentMatchers.{any, eq as eqTo}
import org.mockito.Mockito.{times, verify, when}
import play.api.Application
import play.api.inject.bind
import play.api.test.FakeRequest
import play.api.test.Helpers.*
import services.AccountService
import types.ResultT
import viewmodels.HomePageViewModel
import views.html.HomePageView

import scala.concurrent.Future

class HomePageControllerSpec extends SpecBase {

  val basicViewModel: HomePageViewModel = HomePageViewModel(
    isBusiness = true,
    hasZeroRcaspsAdded = true,
    hasSentFiles = true,
    organisationName = Some("Timmy Ltd"),
    ctUtr = Some(testUtr),
    carfId = testCarfId
  )

  val negativeViewModel: HomePageViewModel = HomePageViewModel(
    isBusiness = false,
    hasZeroRcaspsAdded = false,
    hasSentFiles = false,
    organisationName = None,
    ctUtr = None,
    carfId = testCarfId
  )

  "HomePageController" - {
    "must return OK, instantiate user answers, and return the correct view for a GET when all service calls are successful with a ct utr" in new Setup(
      requestUtr = Some(testUtr.uniqueTaxPayerReference)
    ) {
      when(mockSessionRepository.set(any())) thenReturn Future.successful(true)

      when(mockAppConfig.aeoiEmailAddress) thenReturn "aeoi.enquiries@hmrc.gov.uk"
      when(mockAppConfig.changeContactDetailsIndexUrl) thenReturn "bbb"
      when(mockAppConfig.feedbackUrl(any())) thenReturn "ccc"
      when(mockAppConfig.carfReportingFrontendUploadFileUrl) thenReturn "ddd"
      when(mockAppConfig.carfReportingFrontendResultsPageUrl) thenReturn "results"
      when(mockAppConfig.fileUploadResultsEnabled) thenReturn true

      when(mockSubmissionDetailsConnector.checkForSentFiles(eqTo(testCarfId))(any(), any()))
        .thenReturn(ResultT.fromValue(true))

      when(mockAccountService.getNumberOfRcaspsCurrentlyAdded(eqTo(testCarfId))(any(), any()))
        .thenReturn(ResultT.fromValue(0))
      when(mockAccountService.getUserBusinessSubscriptionData(eqTo(testCarfId))(any(), any())).thenReturn(
        ResultT.fromValue(UserBusinessSubscriptionData(hasOrganisationContactDetails = true, Some("Timmy Ltd")))
      )

      running(application) {
        val request = FakeRequest(GET, routes.HomePageController.onPageLoad().url)
        val result  = route(application, request).value
        val view    = application.injector.instanceOf[HomePageView]

        status(result)          mustEqual OK
        contentAsString(result) mustEqual view(basicViewModel, "aeoi.enquiries@hmrc.gov.uk", "bbb", "ddd", "results")(
          request,
          messages(application)
        ).toString
      }
    }

    "must return OK and the correct view for a GET when all service calls are successful with a ct utr and organisationName is None" in new Setup(
      requestUtr = Some(testUtr.uniqueTaxPayerReference)
    ) {
      when(mockAppConfig.aeoiEmailAddress) thenReturn "aeoi.enquiries@hmrc.gov.uk"
      when(mockAppConfig.changeContactDetailsIndexUrl) thenReturn "bbb"
      when(mockAppConfig.feedbackUrl(any())) thenReturn "ccc"
      when(mockAppConfig.carfReportingFrontendUploadFileUrl) thenReturn "ddd"
      when(mockAppConfig.carfReportingFrontendResultsPageUrl) thenReturn "results"
      when(mockAppConfig.fileUploadResultsEnabled) thenReturn true

      when(mockSubmissionDetailsConnector.checkForSentFiles(eqTo(testCarfId))(any(), any()))
        .thenReturn(ResultT.fromValue(true))

      when(mockAccountService.getNumberOfRcaspsCurrentlyAdded(eqTo(testCarfId))(any(), any()))
        .thenReturn(ResultT.fromValue(0))
      when(mockAccountService.getUserBusinessSubscriptionData(eqTo(testCarfId))(any(), any())).thenReturn(
        ResultT.fromValue(UserBusinessSubscriptionData(hasOrganisationContactDetails = true, None))
      )

      val expectedViewModel: HomePageViewModel = basicViewModel.copy(organisationName = None)

      running(application) {
        val request = FakeRequest(GET, routes.HomePageController.onPageLoad().url)
        val result  = route(application, request).value
        val view    = application.injector.instanceOf[HomePageView]

        status(result)          mustEqual OK
        contentAsString(result) mustEqual view(
          expectedViewModel,
          "aeoi.enquiries@hmrc.gov.uk",
          "bbb",
          "ddd",
          "results"
        )(request, messages(application)).toString
      }
    }

    "must return OK and the correct view for a GET when all service calls are successful for an individual with multiple rcasps" in new Setup(
      requestUtr = None
    ) {
      when(mockAppConfig.aeoiEmailAddress) thenReturn "aeoi.enquiries@hmrc.gov.uk"
      when(mockAppConfig.changeContactDetailsIndexUrl) thenReturn "bbb"
      when(mockAppConfig.feedbackUrl(any())) thenReturn "ccc"
      when(mockAppConfig.carfReportingFrontendUploadFileUrl) thenReturn "ddd"
      when(mockAppConfig.carfReportingFrontendResultsPageUrl) thenReturn "results"
      when(mockAppConfig.fileUploadResultsEnabled) thenReturn true

      when(mockSubmissionDetailsConnector.checkForSentFiles(eqTo(testCarfId))(any(), any()))
        .thenReturn(ResultT.fromValue(false))

      when(mockAccountService.getNumberOfRcaspsCurrentlyAdded(eqTo(testCarfId))(any(), any()))
        .thenReturn(ResultT.fromValue(2))
      when(mockAccountService.getUserBusinessSubscriptionData(eqTo(testCarfId))(any(), any())).thenReturn(
        ResultT.fromValue(UserBusinessSubscriptionData(hasOrganisationContactDetails = false, None))
      )

      running(application) {
        val request = FakeRequest(GET, routes.HomePageController.onPageLoad().url)
        val result  = route(application, request).value
        val view    = application.injector.instanceOf[HomePageView]

        status(result)          mustEqual OK
        contentAsString(result) mustEqual view(
          negativeViewModel,
          "aeoi.enquiries@hmrc.gov.uk",
          "bbb",
          "ddd",
          "results"
        )(request, messages(application)).toString
      }
    }

    "must redirect to journey recovery when the call to getNumberOfRcaspsCurrentlyAdded fails" in new Setup(
      requestUtr = Some(testUtr.uniqueTaxPayerReference)
    ) {
      when(mockAccountService.getNumberOfRcaspsCurrentlyAdded(eqTo(testCarfId))(any(), any()))
        .thenReturn(ResultT.fromError(InternalServerError))

      running(application) {
        val request = FakeRequest(GET, routes.HomePageController.onPageLoad().url)
        val result  = route(application, request).value

        status(result)              mustEqual SEE_OTHER
        redirectLocation(result).value mustBe controllers.routes.JourneyRecoveryController.onPageLoad().url
        verify(mockAccountService).getNumberOfRcaspsCurrentlyAdded(eqTo(testCarfId))(any(), any())
        verify(mockAccountService, times(0)).getUserBusinessSubscriptionData(eqTo(testCarfId))(any(), any())
        verify(mockSubmissionDetailsConnector, times(0)).checkForSentFiles(eqTo(testCarfId))(any(), any())
      }
    }

    "must redirect to journey recovery when the call to getUserBusinessSubscriptionData fails" in new Setup(
      requestUtr = Some(testUtr.uniqueTaxPayerReference)
    ) {
      when(mockAccountService.getNumberOfRcaspsCurrentlyAdded(eqTo(testCarfId))(any(), any()))
        .thenReturn(ResultT.fromValue(0))
      when(mockAccountService.getUserBusinessSubscriptionData(eqTo(testCarfId))(any(), any()))
        .thenReturn(ResultT.fromError(InternalServerError))

      running(application) {
        val request = FakeRequest(GET, routes.HomePageController.onPageLoad().url)
        val result  = route(application, request).value

        status(result)              mustEqual SEE_OTHER
        redirectLocation(result).value mustBe controllers.routes.JourneyRecoveryController.onPageLoad().url
        verify(mockAccountService).getNumberOfRcaspsCurrentlyAdded(eqTo(testCarfId))(any(), any())
        verify(mockAccountService).getUserBusinessSubscriptionData(eqTo(testCarfId))(any(), any())
        verify(mockSubmissionDetailsConnector, times(0)).checkForSentFiles(eqTo(testCarfId))(any(), any())
      }
    }

    "must redirect to journey recovery when the call to checkForSentFiles fails" in new Setup(
      requestUtr = Some(testUtr.uniqueTaxPayerReference)
    ) {
      when(mockAppConfig.fileUploadResultsEnabled) thenReturn true

      when(mockAccountService.getNumberOfRcaspsCurrentlyAdded(eqTo(testCarfId))(any(), any()))
        .thenReturn(ResultT.fromValue(0))
      when(mockAccountService.getUserBusinessSubscriptionData(eqTo(testCarfId))(any(), any())).thenReturn(
        ResultT.fromValue(UserBusinessSubscriptionData(hasOrganisationContactDetails = true, Some("Timmy Ltd")))
      )

      when(mockSubmissionDetailsConnector.checkForSentFiles(eqTo(testCarfId))(any(), any()))
        .thenReturn(ResultT.fromError(InternalServerError))

      running(application) {
        val request = FakeRequest(GET, routes.HomePageController.onPageLoad().url)
        val result  = route(application, request).value

        status(result)              mustEqual SEE_OTHER
        redirectLocation(result).value mustBe controllers.routes.JourneyRecoveryController.onPageLoad().url
        verify(mockAccountService).getNumberOfRcaspsCurrentlyAdded(eqTo(testCarfId))(any(), any())
        verify(mockAccountService).getUserBusinessSubscriptionData(eqTo(testCarfId))(any(), any())
        verify(mockSubmissionDetailsConnector).checkForSentFiles(eqTo(testCarfId))(any(), any())
      }
    }

    "must return OK with hasSentFiles = false without calling SubmissionDetailsConnector when file-upload-results-enabled is false in config" in new Setup(
      requestUtr = Some(testUtr.uniqueTaxPayerReference)
    ) {
      when(mockAppConfig.aeoiEmailAddress) thenReturn "aeoi.enquiries@hmrc.gov.uk"
      when(mockAppConfig.changeContactDetailsIndexUrl) thenReturn "bbb"
      when(mockAppConfig.feedbackUrl(any())) thenReturn "ccc"
      when(mockAppConfig.carfReportingFrontendUploadFileUrl) thenReturn "ddd"
      when(mockAppConfig.carfReportingFrontendResultsPageUrl) thenReturn "results"
      when(mockAppConfig.fileUploadResultsEnabled) thenReturn false

      when(mockAccountService.getNumberOfRcaspsCurrentlyAdded(eqTo(testCarfId))(any(), any()))
        .thenReturn(ResultT.fromValue(0))
      when(mockAccountService.getUserBusinessSubscriptionData(eqTo(testCarfId))(any(), any())).thenReturn(
        ResultT.fromValue(UserBusinessSubscriptionData(hasOrganisationContactDetails = true, None))
      )

      val expectedViewModel: HomePageViewModel = basicViewModel.copy(organisationName = None, hasSentFiles = false)

      running(application) {
        val request = FakeRequest(GET, routes.HomePageController.onPageLoad().url)
        val result  = route(application, request).value
        val view    = application.injector.instanceOf[HomePageView]

        status(result)          mustEqual OK
        contentAsString(result) mustEqual view(
          expectedViewModel,
          "aeoi.enquiries@hmrc.gov.uk",
          "bbb",
          "ddd",
          "results"
        )(request, messages(application)).toString

        verify(mockAccountService).getNumberOfRcaspsCurrentlyAdded(eqTo(testCarfId))(any(), any())
        verify(mockAccountService).getUserBusinessSubscriptionData(eqTo(testCarfId))(any(), any())
        verify(mockSubmissionDetailsConnector, times(0)).checkForSentFiles(eqTo(testCarfId))(any(), any())
      }
    }
  }

  class Setup(
      requestUtr: Option[String] = None,
      userAnswers: Option[UserAnswers] = None
  ) {
    val mockAccountService: AccountService                         = mock[AccountService]
    val mockSubmissionDetailsConnector: SubmissionDetailsConnector = mock[SubmissionDetailsConnector]
    val mockAppConfig: FrontendAppConfig                           = mock[FrontendAppConfig]

    val application: Application =
      applicationBuilder(requestUtr = requestUtr, userAnswers = userAnswers)
        .overrides(
          bind[AccountService].toInstance(mockAccountService),
          bind[SubmissionDetailsConnector].toInstance(mockSubmissionDetailsConnector),
          bind[FrontendAppConfig].toInstance(mockAppConfig)
        )
        .build()
  }
}
