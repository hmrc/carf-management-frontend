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

import cats.syntax.all.*
import config.Constants.carfRcaspAddedTemplateId
import controllers.actions.{CtUtrRetrievalAction, DataRequiredAction, DataRetrievalAction, IdentifierAction, SubmissionLockAction}
import pages.changeDetails.ChangeRcaspCachedDetails
import pages.organisation.{OverwritableOrganisationName, ReportForRegisteredBusinessPage}
import pages.{RcaspIdPage, SubmissionSucceededPage}
import play.api.Logging
import play.api.i18n.{I18nSupport, MessagesApi}
import play.api.mvc.{Action, AnyContent, MessagesControllerComponents}
import repositories.SessionRepository
import services.{AuditService, EmailService, RcaspSubmissionService}
import uk.gov.hmrc.play.bootstrap.frontend.controller.FrontendBaseController
import utils.RegisteredBusinessDetailsHelper
import views.html.organisation.RegisteredBusinessCheckDetailsView

import javax.inject.Inject
import scala.concurrent.{ExecutionContext, Future}

class RegisteredBusinessCheckDetailsController @Inject() (
    override val messagesApi: MessagesApi,
    sessionRepository: SessionRepository,
    identify: IdentifierAction,
    ctUtrRetrievalAction: CtUtrRetrievalAction,
    getData: DataRetrievalAction,
    requireData: DataRequiredAction,
    submissionLock: SubmissionLockAction,
    view: RegisteredBusinessCheckDetailsView,
    val controllerComponents: MessagesControllerComponents,
    helper: RegisteredBusinessDetailsHelper,
    rcaspSubmissionService: RcaspSubmissionService,
    auditService: AuditService,
    emailService: EmailService
)(implicit ec: ExecutionContext)
    extends FrontendBaseController
    with I18nSupport
    with Logging {

  def onPageLoad: Action[AnyContent] = (identify andThen getData() andThen submissionLock andThen requireData) {
    implicit request =>
      val userAnswers          = request.userAnswers
      lazy val ifEmptyProtocol = Redirect(controllers.routes.InformationMissingController.onPageLoad())

      userAnswers
        .get(ChangeRcaspCachedDetails)
        .fold {
          userAnswers.get(ReportForRegisteredBusinessPage) match {
            case Some(true) =>
              (
                userAnswers.get(OverwritableOrganisationName),
                helper.getRegisteredBusinessSection(userAnswers, changeJourney = false)
              ).mapN { (name, section) =>
                Ok(view(section, name))
              }.getOrElse {
                logger.warn(
                  "[RegisteredBusinessCheckDetailsController][onPageLoad] Error! Could not load page due to missing answers"
                )
                ifEmptyProtocol
              }
            case _          =>
              logger.warn(
                "[RegisteredBusinessCheckDetailsController][onPageLoad] ReportForRegisteredBusiness is false or missing. Redirecting to SIIM."
              )
              ifEmptyProtocol
          }
        } { _ =>
          logger.warn(
            "[RegisteredBusinessCheckDetailsController][onPageLoad] ChangeRcaspCachedDetails must not be populated on RegisteredBusinessCheckDetails"
          )
          Redirect(controllers.routes.JourneyRecoveryController.onPageLoad().url)
        }
  }

  def onSubmit: Action[AnyContent] =
    (identify andThen ctUtrRetrievalAction() andThen getData() andThen submissionLock andThen requireData).async {
      implicit request =>
        request.utr match {
          case Some(utr) =>
            rcaspSubmissionService
              .createRegisteredBusinessRcasp(request.carfId, utr, request.userAnswers)
              .value
              .flatMap {
                case Right(response) =>
                  val rcaspId = response.ResponseDetails.ReturnParameters.Value

                  for {
                    _                 <- auditService
                                           .auditAddRcasp(request.userAnswers)
                                           .recover { case e =>
                                             logger.debug(
                                               s"[RegisteredBusinessCheckDetailsController][onPageLoad] Auditing Management failed due to $e"
                                             )
                                             ()
                                           }
                                           .value
                    ua                <- Future.fromTry(request.userAnswers.set(RcaspIdPage, rcaspId))
                    uaWithSuccessFlag <- Future.fromTry(ua.set(SubmissionSucceededPage, true))
                    _                 <- sessionRepository.set(uaWithSuccessFlag)
                    _                 <- {
                                           uaWithSuccessFlag.getRegisteredBusinessOrganisationNameMaybe match {
                                             case Some(rcaspName) =>
                                               emailService.sendEmails(request.carfId, rcaspName, rcaspId, carfRcaspAddedTemplateId)
                                             case None            =>
                                               logger.warn(
                                                 "[RegisteredBusinessCheckDetailsController][onSubmit] Could not retrieve RCASP Name"
                                               )
                                               Future.successful((): Unit)
                                           }
                                         }.recover { case _ => () }
                  } yield Redirect(controllers.routes.RcaspAddedConfirmationController.onPageLoad())
                case Left(error)     =>
                  logger.warn(s"[RegisteredBusinessCheckDetailsController][onSubmit] Unable to add RCASP: $error")
                  Future.successful(Redirect(controllers.routes.JourneyRecoveryController.onPageLoad()))
              }
          case None      =>
            logger.warn("[RegisteredBusinessCheckDetailsController][onSubmit] CT UTR not found in request")
            Future.successful(Redirect(controllers.routes.JourneyRecoveryController.onPageLoad()))
        }
    }
}
