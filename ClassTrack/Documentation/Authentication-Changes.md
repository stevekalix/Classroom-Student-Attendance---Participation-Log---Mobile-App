# Authentication enhancement file inventory

The entries below cover the recovery and password-visibility changes relative to the starting revision `96adc85`. The Xcode project, shared scheme, build settings, baseline tests and frontend README were recovered from `16bff1d`. The project and tests also include the new sources and scenarios.

## Backend

| Change | File |
|---|---|
| Modified | [.env.example](../Backend/.env.example) |
| Modified | [README.md](../Backend/README.md) |
| Modified | [compose.yaml](../Backend/compose.yaml) |
| Modified | [pom.xml](../Backend/pom.xml) |
| New | [src/main/java/com/classtrack/config/RecoveryConfig.java](../Backend/src/main/java/com/classtrack/config/RecoveryConfig.java) |
| Modified | [src/main/java/com/classtrack/controller/AuthController.java](../Backend/src/main/java/com/classtrack/controller/AuthController.java) |
| New | [src/main/java/com/classtrack/dto/request/RecoveryEmailRequest.java](../Backend/src/main/java/com/classtrack/dto/request/RecoveryEmailRequest.java) |
| Modified | [src/main/java/com/classtrack/dto/request/RegisterRequest.java](../Backend/src/main/java/com/classtrack/dto/request/RegisterRequest.java) |
| New | [src/main/java/com/classtrack/dto/request/ResetPasswordRequest.java](../Backend/src/main/java/com/classtrack/dto/request/ResetPasswordRequest.java) |
| New | [src/main/java/com/classtrack/dto/request/StrongPassword.java](../Backend/src/main/java/com/classtrack/dto/request/StrongPassword.java) |
| New | [src/main/java/com/classtrack/dto/request/VerifyOtpRequest.java](../Backend/src/main/java/com/classtrack/dto/request/VerifyOtpRequest.java) |
| New | [src/main/java/com/classtrack/entity/PasswordResetToken.java](../Backend/src/main/java/com/classtrack/entity/PasswordResetToken.java) |
| Modified | [src/main/java/com/classtrack/entity/Teacher.java](../Backend/src/main/java/com/classtrack/entity/Teacher.java) |
| New | [src/main/java/com/classtrack/repository/PasswordResetTokenRepository.java](../Backend/src/main/java/com/classtrack/repository/PasswordResetTokenRepository.java) |
| Modified | [src/main/java/com/classtrack/security/AuthRateLimitFilter.java](../Backend/src/main/java/com/classtrack/security/AuthRateLimitFilter.java) |
| Modified | [src/main/java/com/classtrack/security/CustomUserDetailsService.java](../Backend/src/main/java/com/classtrack/security/CustomUserDetailsService.java) |
| Modified | [src/main/java/com/classtrack/security/JwtAuthenticationFilter.java](../Backend/src/main/java/com/classtrack/security/JwtAuthenticationFilter.java) |
| Modified | [src/main/java/com/classtrack/security/JwtService.java](../Backend/src/main/java/com/classtrack/security/JwtService.java) |
| Modified | [src/main/java/com/classtrack/security/SecurityConfig.java](../Backend/src/main/java/com/classtrack/security/SecurityConfig.java) |
| New | [src/main/java/com/classtrack/service/PasswordResetService.java](../Backend/src/main/java/com/classtrack/service/PasswordResetService.java) |
| New | [src/main/java/com/classtrack/service/RecoveryMail.java](../Backend/src/main/java/com/classtrack/service/RecoveryMail.java) |
| New | [src/main/java/com/classtrack/service/RecoverySecrets.java](../Backend/src/main/java/com/classtrack/service/RecoverySecrets.java) |
| Modified | [src/main/java/com/classtrack/service/impl/AuthServiceImpl.java](../Backend/src/main/java/com/classtrack/service/impl/AuthServiceImpl.java) |
| Modified | [src/main/resources/application.properties](../Backend/src/main/resources/application.properties) |
| New | [src/main/resources/db/migration/V5__password_recovery.sql](../Backend/src/main/resources/db/migration/V5__password_recovery.sql) |
| Modified | [src/test/java/com/classtrack/ApiIntegrationTest.java](../Backend/src/test/java/com/classtrack/ApiIntegrationTest.java) |
| New | [src/test/java/com/classtrack/IsolatedMySqlTest.java](../Backend/src/test/java/com/classtrack/IsolatedMySqlTest.java) |
| New | [src/test/java/com/classtrack/RecoveryIntegrationTest.java](../Backend/src/test/java/com/classtrack/RecoveryIntegrationTest.java) |
| New | [src/test/java/com/classtrack/RecoveryUnitTest.java](../Backend/src/test/java/com/classtrack/RecoveryUnitTest.java) |
| Modified | [src/test/java/com/classtrack/ServiceUnitTest.java](../Backend/src/test/java/com/classtrack/ServiceUnitTest.java) |

## iOS

| Change | File |
|---|---|
| Restored | [ClassTrack.xcodeproj/project.pbxproj](../Frontend/ClassTrack.xcodeproj/project.pbxproj) |
| Restored | [ClassTrack.xcodeproj/xcshareddata/xcschemes/ClassTrack.xcscheme](../Frontend/ClassTrack.xcodeproj/xcshareddata/xcschemes/ClassTrack.xcscheme) |
| Modified | [ClassTrack/App/RootView.swift](../Frontend/ClassTrack/App/RootView.swift) |
| New | [ClassTrack/Components/PasswordInputField.swift](../Frontend/ClassTrack/Components/PasswordInputField.swift) |
| Modified | [ClassTrack/Core/Network/APIClient.swift](../Frontend/ClassTrack/Core/Network/APIClient.swift) |
| Modified | [ClassTrack/Core/Network/APIEndpoint.swift](../Frontend/ClassTrack/Core/Network/APIEndpoint.swift) |
| New | [ClassTrack/Features/Authentication/Models/PasswordResetModels.swift](../Frontend/ClassTrack/Features/Authentication/Models/PasswordResetModels.swift) |
| Modified | [ClassTrack/Features/Authentication/ViewModels/AuthViewModel.swift](../Frontend/ClassTrack/Features/Authentication/ViewModels/AuthViewModel.swift) |
| New | [ClassTrack/Features/Authentication/ViewModels/PasswordResetViewModel.swift](../Frontend/ClassTrack/Features/Authentication/ViewModels/PasswordResetViewModel.swift) |
| New | [ClassTrack/Features/Authentication/Views/ForgotPasswordView.swift](../Frontend/ClassTrack/Features/Authentication/Views/ForgotPasswordView.swift) |
| Modified | [ClassTrack/Features/Authentication/Views/LoginView.swift](../Frontend/ClassTrack/Features/Authentication/Views/LoginView.swift) |
| New | [ClassTrack/Features/Authentication/Views/OTPVerificationView.swift](../Frontend/ClassTrack/Features/Authentication/Views/OTPVerificationView.swift) |
| Modified | [ClassTrack/Features/Authentication/Views/RegisterView.swift](../Frontend/ClassTrack/Features/Authentication/Views/RegisterView.swift) |
| New | [ClassTrack/Features/Authentication/Views/ResetPasswordView.swift](../Frontend/ClassTrack/Features/Authentication/Views/ResetPasswordView.swift) |
| Modified | [ClassTrack/Services/AuthService.swift](../Frontend/ClassTrack/Services/AuthService.swift) |
| Modified | [ClassTrack/Utilities/Validators.swift](../Frontend/ClassTrack/Utilities/Validators.swift) |
| Restored | [ClassTrackTests/ClassTrackTests.swift](../Frontend/ClassTrackTests/ClassTrackTests.swift) |
| Restored | [ClassTrackUITests/ClassTrackUITests.swift](../Frontend/ClassTrackUITests/ClassTrackUITests.swift) |
| Restored | [Config/Debug.xcconfig](../Frontend/Config/Debug.xcconfig) |
| Restored | [Config/Info-Debug.plist](../Frontend/Config/Info-Debug.plist) |
| Restored | [Config/Info-Release.plist](../Frontend/Config/Info-Release.plist) |
| Restored | [Config/Release.xcconfig](../Frontend/Config/Release.xcconfig) |
| Restored | [README.md](../Frontend/README.md) |

## Documentation

| Change | File |
|---|---|
| Modified | [ClassTrack/Documentation/API-Documentation.md](API-Documentation.md) |
| Modified | [ClassTrack/Documentation/Architecture.md](Architecture.md) |
| New | [ClassTrack/Documentation/Authentication-Changes.md](Authentication-Changes.md) |
| Modified | [ClassTrack/Documentation/ClassTrack.postman_collection.json](ClassTrack.postman_collection.json) |
| Modified | [ClassTrack/Documentation/DatabaseDesign.md](DatabaseDesign.md) |
| Modified | [ClassTrack/Documentation/Testing.md](Testing.md) |
| Modified | [ClassTrack/Documentation/Troubleshooting.md](Troubleshooting.md) |
| Modified | [README.md](../../README.md) |
