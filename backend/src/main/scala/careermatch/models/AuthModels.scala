package careermatch.models

import spray.json.*
import DefaultJsonProtocol.*
import java.time.Instant

case class User(
  id: Int,
  email: String,
  passwordHash: String,
  name: String,
  emailVerified: Boolean,
  googleId: Option[String],
  createdAt: Instant
)

case class UserResponse(
  id: Int,
  email: String,
  name: String,
  emailVerified: Boolean
)

object UserResponse:
  given RootJsonFormat[UserResponse] = jsonFormat4(UserResponse.apply)

case class RegisterRequest(
  email: String,
  password: String,
  name: String
)

object RegisterRequest:
  given RootJsonFormat[RegisterRequest] = jsonFormat3(RegisterRequest.apply)

case class LoginRequest(
  email: String,
  password: String
)

object LoginRequest:
  given RootJsonFormat[LoginRequest] = jsonFormat2(LoginRequest.apply)

case class GoogleAuthRequest(
  idToken: String
)

object GoogleAuthRequest:
  given RootJsonFormat[GoogleAuthRequest] = jsonFormat1(GoogleAuthRequest.apply)

case class AuthResponse(
  token: String,
  user: UserResponse
)

object AuthResponse:
  given RootJsonFormat[AuthResponse] = jsonFormat2(AuthResponse.apply)

case class VerifyEmailRequest(
  token: String
)

object VerifyEmailRequest:
  given RootJsonFormat[VerifyEmailRequest] = jsonFormat1(VerifyEmailRequest.apply)

case class ResendVerificationRequest(
  email: String
)

object ResendVerificationRequest:
  given RootJsonFormat[ResendVerificationRequest] = jsonFormat1(ResendVerificationRequest.apply)

case class MessageResponse(
  message: String
)

object MessageResponse:
  given RootJsonFormat[MessageResponse] = jsonFormat1(MessageResponse.apply)

case class ErrorResponse(
  error: String
)

object ErrorResponse:
  given RootJsonFormat[ErrorResponse] = jsonFormat1(ErrorResponse.apply)

object AuthJsonFormats extends DefaultJsonProtocol:
  given RootJsonFormat[UserResponse] = UserResponse.given_RootJsonFormat_UserResponse
  given RootJsonFormat[RegisterRequest] = RegisterRequest.given_RootJsonFormat_RegisterRequest
  given RootJsonFormat[LoginRequest] = LoginRequest.given_RootJsonFormat_LoginRequest
  given RootJsonFormat[GoogleAuthRequest] = GoogleAuthRequest.given_RootJsonFormat_GoogleAuthRequest
  given RootJsonFormat[AuthResponse] = AuthResponse.given_RootJsonFormat_AuthResponse
  given RootJsonFormat[VerifyEmailRequest] = VerifyEmailRequest.given_RootJsonFormat_VerifyEmailRequest
  given RootJsonFormat[ResendVerificationRequest] = ResendVerificationRequest.given_RootJsonFormat_ResendVerificationRequest
  given RootJsonFormat[MessageResponse] = MessageResponse.given_RootJsonFormat_MessageResponse
  given RootJsonFormat[ErrorResponse] = ErrorResponse.given_RootJsonFormat_ErrorResponse
