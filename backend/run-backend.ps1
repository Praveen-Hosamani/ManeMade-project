# e:\ManeMade-project\backend\run-backend.ps1
# This script runs the Spring Boot backend using the local Maven installation.

Write-Host "Starting ManeMade Backend..." -ForegroundColor Cyan

if ([string]::IsNullOrWhiteSpace($env:ADMIN_APPROVAL_PASSWORD)) {
    $userAdminPassword = [Environment]::GetEnvironmentVariable("ADMIN_APPROVAL_PASSWORD", "User")
    if (-not [string]::IsNullOrWhiteSpace($userAdminPassword)) {
        $env:ADMIN_APPROVAL_PASSWORD = $userAdminPassword
        Write-Host "Admin approval password loaded from the current user's environment." -ForegroundColor Green
    }
}

# Set local Maven path
$MAVEN_BIN = "$PSScriptRoot\..\tools\maven\bin\mvn.cmd"

# Run Spring Boot from the script's directory
& $MAVEN_BIN spring-boot:run
