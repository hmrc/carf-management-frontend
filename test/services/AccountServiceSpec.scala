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
import cats.data.EitherT
import connectors.{RcaspConnector, SubscriptionConnector}
import models.errors.ApiError
import models.UserBusinessSubscriptionData
import models.errors.ApiError.{InternalServerError, NotFoundError}
import models.responses.DisplaySubscriptionResponse
import models.viewAndUpdateRcasp.RcaspDetails
import org.mockito.ArgumentMatchers.{any, eq as eqTo}
import org.mockito.Mockito.{reset, times, verify, when}
import types.ResultT

import scala.concurrent.Future

class AccountServiceSpec extends SpecBase {

  val mockRcaspConnector: RcaspConnector               = mock[RcaspConnector]
  val mockSubscriptionConnector: SubscriptionConnector = mock[SubscriptionConnector]

  val accountService: AccountService = new AccountService(mockRcaspConnector, mockSubscriptionConnector)

  override def beforeEach(): Unit = {
    super.beforeEach()
    reset(mockRcaspConnector, mockSubscriptionConnector)
  }

  "AccountService" - {
    ".getNumberOfRcaspsCurrentlyAdded" - {
      "must return a Right with the number of rcasps added when the view rcasp call succeeds" - {
        "when there are 0 rcasps" in {
          when(mockRcaspConnector.viewRcasp(eqTo(testCarfId))(any(), any())).thenReturn(ResultT.fromValue(List.empty))

          val result: ResultT[Int] = accountService.getNumberOfRcaspsCurrentlyAdded(testCarfId)

          result.value.futureValue mustBe Right(0)

          verify(mockRcaspConnector, times(1)).viewRcasp(eqTo(testCarfId))(any(), any())
        }

        "when there is 1 rcasp" in {
          val rcaspList = List(organisationRcaspDetailsViewUpdate)

          when(mockRcaspConnector.viewRcasp(eqTo(testCarfId))(any(), any())).thenReturn(ResultT.fromValue(rcaspList))

          val result: ResultT[Int] = accountService.getNumberOfRcaspsCurrentlyAdded(testCarfId)

          result.value.futureValue mustBe Right(1)

          verify(mockRcaspConnector, times(1)).viewRcasp(eqTo(testCarfId))(any(), any())
        }

        "when there are 4 rcasps" in {
          val rcaspList = List(
            individualRcaspDetailsViewUpdate,
            organisationRcaspDetailsViewUpdate,
            individualRcaspDetailsViewUpdate,
            organisationRcaspDetailsViewUpdate
          )

          when(mockRcaspConnector.viewRcasp(eqTo(testCarfId))(any(), any())).thenReturn(ResultT.fromValue(rcaspList))

          val result: ResultT[Int] = accountService.getNumberOfRcaspsCurrentlyAdded(testCarfId)

          result.value.futureValue mustBe Right(4)

          verify(mockRcaspConnector, times(1)).viewRcasp(eqTo(testCarfId))(any(), any())
        }
      }

      "must return a Left when the connector returns an error" in {
        when(mockRcaspConnector.viewRcasp(eqTo(testCarfId))(any(), any()))
          .thenReturn(ResultT.fromError(InternalServerError))

        val result: ResultT[Int] = accountService.getNumberOfRcaspsCurrentlyAdded(testCarfId)

        result.value.futureValue mustBe Left(InternalServerError)

        verify(mockRcaspConnector, times(1)).viewRcasp(eqTo(testCarfId))(any(), any())
      }
    }

    ".getRcaspDetails" - {
      "must return a Right with RcaspDetails" in {
        val rcaspList = List(
          individualRcaspDetailsViewUpdate.copy(RCASPID = "RCASP1"),
          organisationRcaspDetailsViewUpdate.copy(RCASPID = "RCASP2"),
          individualRcaspDetailsViewUpdate,
          organisationRcaspDetailsViewUpdate.copy(RCASPID = "RCASP3")
        )

        when(mockRcaspConnector.viewRcasp(eqTo(testCarfId))(any(), any())).thenReturn(ResultT.fromValue(rcaspList))

        val result: ResultT[RcaspDetails] = accountService.getRcaspDetails(testCarfId, rcaspId)

        result.value.futureValue mustBe Right(individualRcaspDetailsViewUpdate)

        verify(mockRcaspConnector, times(1)).viewRcasp(eqTo(testCarfId))(any(), any())
      }

      "must return a Right with RcaspDetails when an RCASPID matches after converting to uppercase" in {
        val rcaspList = List(
          individualRcaspDetailsViewUpdate.copy(RCASPID = "RCASP1"),
          organisationRcaspDetailsViewUpdate.copy(RCASPID = "RCASP2"),
          individualRcaspDetailsViewUpdate.copy(RCASPID = "ZMcar0123456789"),
          organisationRcaspDetailsViewUpdate.copy(RCASPID = "RCASP3")
        )

        when(mockRcaspConnector.viewRcasp(eqTo(testCarfId))(any(), any())).thenReturn(ResultT.fromValue(rcaspList))

        val result: ResultT[RcaspDetails] = accountService.getRcaspDetails(testCarfId, "zmCAR0123456789")

        result.value.futureValue mustBe Right(individualRcaspDetailsViewUpdate.copy(RCASPID = "ZMcar0123456789"))

        verify(mockRcaspConnector, times(1)).viewRcasp(eqTo(testCarfId))(any(), any())
      }

      "must return a Left when the connector returns an error" in {
        when(mockRcaspConnector.viewRcasp(eqTo(testCarfId))(any(), any()))
          .thenReturn(ResultT.fromError(InternalServerError))

        val result: ResultT[RcaspDetails] = accountService.getRcaspDetails(testCarfId, rcaspId)

        result.value.futureValue mustBe Left(InternalServerError)

        verify(mockRcaspConnector, times(1)).viewRcasp(eqTo(testCarfId))(any(), any())
      }

      "must return a Left with NotFoundError when the connector response does not contain details for the RCASPID" in {
        val rcaspList = List(
          individualRcaspDetailsViewUpdate.copy(RCASPID = "RCASP1"),
          organisationRcaspDetailsViewUpdate.copy(RCASPID = "RCASP2")
        )

        when(mockRcaspConnector.viewRcasp(eqTo(testCarfId))(any(), any())).thenReturn(ResultT.fromValue(rcaspList))

        val result: ResultT[RcaspDetails] = accountService.getRcaspDetails(testCarfId, rcaspId)

        result.value.futureValue mustBe Left(NotFoundError)

        verify(mockRcaspConnector, times(1)).viewRcasp(eqTo(testCarfId))(any(), any())
      }
    }

    ".getUserBusinessSubscriptionData" - {
      "must return a Right when individual contact details are present" in {
        when(mockSubscriptionConnector.displaySubscription(eqTo(testCarfId))(any(), any()))
          .thenReturn(ResultT.fromValue(testIndividualDisplaySubscriptionResponse))

        val result: ResultT[UserBusinessSubscriptionData] = accountService.getUserBusinessSubscriptionData(testCarfId)

        result.value.futureValue mustBe Right(
          UserBusinessSubscriptionData(hasOrganisationContactDetails = false, organisationName = None)
        )

        verify(mockSubscriptionConnector, times(1)).displaySubscription(eqTo(testCarfId))(any(), any())
      }

      "must return a Right when organisation contact details are present with trading name" in {
        when(mockSubscriptionConnector.displaySubscription(eqTo(testCarfId))(any(), any()))
          .thenReturn(ResultT.fromValue(testOrganisationDisplaySubscriptionResponse(Some(testTradingName))))

        val result: ResultT[UserBusinessSubscriptionData] = accountService.getUserBusinessSubscriptionData(testCarfId)

        result.value.futureValue mustBe Right(
          UserBusinessSubscriptionData(hasOrganisationContactDetails = true, organisationName = Some(testTradingName))
        )

        verify(mockSubscriptionConnector, times(1)).displaySubscription(eqTo(testCarfId))(any(), any())
      }

      "must return a Right when organisation contact details are present without trading name" in {
        when(mockSubscriptionConnector.displaySubscription(eqTo(testCarfId))(any(), any()))
          .thenReturn(ResultT.fromValue(testOrganisationDisplaySubscriptionResponse(None)))

        val result: ResultT[UserBusinessSubscriptionData] = accountService.getUserBusinessSubscriptionData(testCarfId)

        result.value.futureValue mustBe Right(
          UserBusinessSubscriptionData(hasOrganisationContactDetails = true, organisationName = None)
        )

        verify(mockSubscriptionConnector, times(1)).displaySubscription(eqTo(testCarfId))(any(), any())
      }

      "must return a Left when both individual and organisation contact details are present" in {
        when(mockSubscriptionConnector.displaySubscription(eqTo(testCarfId))(any(), any()))
          .thenReturn(ResultT.fromValue(testInvalidSubscriptionResponseBoth))

        val result: ResultT[UserBusinessSubscriptionData] = accountService.getUserBusinessSubscriptionData(testCarfId)

        result.value.futureValue mustBe Left(InternalServerError)

        verify(mockSubscriptionConnector, times(1)).displaySubscription(eqTo(testCarfId))(any(), any())
      }

      "must return a Left when neither individual nor organisation contact details are present" in {
        when(mockSubscriptionConnector.displaySubscription(eqTo(testCarfId))(any(), any()))
          .thenReturn(ResultT.fromValue(testInvalidSubscriptionResponseNeither))

        val result: ResultT[UserBusinessSubscriptionData] = accountService.getUserBusinessSubscriptionData(testCarfId)

        result.value.futureValue mustBe Left(InternalServerError)

        verify(mockSubscriptionConnector, times(1)).displaySubscription(eqTo(testCarfId))(any(), any())
      }

      "must return a Left when the connector returns an error" in {
        when(mockSubscriptionConnector.displaySubscription(eqTo(testCarfId))(any(), any()))
          .thenReturn(ResultT.fromError(InternalServerError))

        val result: ResultT[UserBusinessSubscriptionData] = accountService.getUserBusinessSubscriptionData(testCarfId)

        result.value.futureValue mustBe Left(InternalServerError)

        verify(mockSubscriptionConnector, times(1)).displaySubscription(eqTo(testCarfId))(any(), any())
      }
    }

    ".getDisplaySubscription" - {

      "should successfully display subscription with valid carf id" in {
        when(mockSubscriptionConnector.displaySubscription(any[String])(any(), any())).thenReturn(
          EitherT.rightT[Future, ApiError](testIndividualDisplaySubscriptionResponse)
        )

        val result = accountService.getDisplaySubscription(carfId).value.futureValue

        result mustBe Right(testIndividualDisplaySubscriptionResponse)
        verify(mockSubscriptionConnector).displaySubscription(any[String])(any(), any())
      }

      "should return error when connector fails" in {
        when(mockSubscriptionConnector.displaySubscription(any[String])(any(), any())).thenReturn(
          EitherT.leftT[Future, DisplaySubscriptionResponse](InternalServerError)
        )

        val result = accountService.getDisplaySubscription(carfId).value.futureValue

        result mustBe Left(InternalServerError)
      }
    }
  }
}
