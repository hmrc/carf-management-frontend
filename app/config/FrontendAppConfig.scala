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

package config

import com.google.inject.{Inject, Singleton}
import play.api.Configuration
import play.api.mvc.RequestHeader
import uk.gov.hmrc.play.bootstrap.config.ServicesConfig

@Singleton
class FrontendAppConfig @Inject() (configuration: Configuration, servicesConfig: ServicesConfig) {

  val host: String    = configuration.get[String]("host")
  val appName: String = configuration.get[String]("appName")

  private val carfAccountHost: String = servicesConfig.baseUrl("carf-account")
  val carfAccountBaseUrl: String      = s"$carfAccountHost/carf-account"

  private val carfReportingHost: String = servicesConfig.baseUrl("carf-reporting")
  val carfReportingBaseUrl: String      = s"$carfReportingHost/carf-reporting"

  private val addressLookupHost: String = servicesConfig.baseUrl("address-lookup")
  lazy val addressLookupBaseUrl: String = s"$addressLookupHost/address-lookup"

  private val contactHost                  = configuration.get[String]("contact-frontend.host")
  private val contactFormServiceIdentifier = "carf-management-frontend"

  def feedbackUrl(implicit request: RequestHeader): String =
    s"$contactHost/contact/beta-feedback?service=$contactFormServiceIdentifier&backUrl=${host + request.uri}"

  val loginUrl: String                     = configuration.get[String]("urls.login")
  val loginContinueUrl: String             = configuration.get[String]("urls.loginContinue")
  val signOutUrl: String                   = configuration.get[String]("urls.signOut")
  val signedOutPageUrl: String             = configuration.get[String]("urls.signedOut")
  val registrationUrl: String              = configuration.get[String]("urls.registration")
  val changeContactDetailsIndexUrl: String = configuration.get[String]("urls.changeContactDetails")

  private lazy val carfReportingFrontendBaseUrl: String = configuration.get[String]("urls.reportingFrontendBaseUrl")
  lazy val carfReportingFrontendUploadFileUrl: String   =
    s"$carfReportingFrontendBaseUrl/send-a-cryptoasset-report/upload-file"
  lazy val carfReportingFrontendResultsPageUrl: String  =
    s"$carfReportingFrontendBaseUrl/send-a-cryptoasset-report/details-of-files-you-have-sent"

  val aeoiEmailAddress: String             = configuration.get("email.aeoi")
  lazy val carfDigitalEmailAddress: String = configuration.get("email.carfDigital")

  val emailUrl: String        = s"${servicesConfig.baseUrl("email")}/hmrc/email"
  val emailSendForce: Boolean = servicesConfig.getBoolean("microservice.services.email.force")

  private val exitSurveyBaseUrl: String = configuration.get[String]("urls.feedbackFrontendBase")
  val exitSurveyUrl: String             = s"$exitSurveyBaseUrl/feedback/carf-management-frontend?useServiceNavigation"

  val languageTranslationEnabled: Boolean =
    configuration.get[Boolean]("features.welsh-translation")

  val fileUploadResultsEnabled: Boolean = configuration.get[Boolean]("features.file-upload-results-enabled")

  val timeout: Int   = configuration.get[Int]("timeout-dialog.timeout")
  val countdown: Int = configuration.get[Int]("timeout-dialog.countdown")

  val cacheTtl: Long = configuration.get[Int]("mongodb.timeToLiveInSeconds")

  val mongoEncryptionEnabled: Boolean = configuration.get[Boolean]("mongodb.encryptionEnabled")

  val enrolmentKey: String   = configuration.get[String]("keys.enrolmentKey.carf")
  val ctEnrolmentKey: String = configuration.get[String]("keys.enrolmentKey.ct")

  val countryCodeJson: String = configuration.get[String]("countryCodeJson")

  val passcode: String              = configuration.get[String]("passcode")
  val passcodeCheckEnabled: Boolean = configuration.get[Boolean]("features.passcodeCheckEnabled")
}
