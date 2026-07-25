$ErrorActionPreference = "Stop"
$base = if ($env:API_URL) { $env:API_URL } else { "http://localhost:8080/api" }

function Login([string]$mobile) {
  $body = @{ mobileNumber = $mobile; otp = "123456" } | ConvertTo-Json
  (Invoke-RestMethod -Method Post -Uri "$base/auth/verify-otp" -ContentType "application/json" -Body $body).token
}
function Post([string]$path, [object]$body, [string]$token) {
  Invoke-RestMethod -Method Post -Uri "$base$path" -ContentType "application/json" `
    -Headers @{ Authorization = "Bearer $token" } -Body ($body | ConvertTo-Json -Depth 8)
}

$citizen = Login "9876543210"
$registrar = Login "9000000000"
$application = Post "/applications" @{
  brideName = "Anita Rao"
  brideDateOfBirth = "1998-01-01"
  groomName = "Rahul Kumar"
  groomDateOfBirth = "1996-01-01"
  marriageDate = (Get-Date).AddDays(-1).ToString("yyyy-MM-dd")
  venue = "Hyderabad"
  address = "Telangana"
  witnesses = @(
    @{ name = "Witness One"; mobileNumber = "9111111111"; address = "Hyderabad" },
    @{ name = "Witness Two"; mobileNumber = "9222222222"; address = "Hyderabad" }
  )
  documentTypes = @("BRIDE_ID", "GROOM_ID", "WITNESS_ID", "MARRIAGE_PHOTO")
} $citizen

$submitted = Post "/applications/$($application.id)/submit" @{} $citizen
if ($submitted.status -ne "SUBMITTED") { throw "Submission failed" }
$corrected = Post "/registrar/applications/$($application.id)/request-correction" @{ reason = "Confirm venue" } $registrar
if ($corrected.status -ne "CORRECTION_REQUESTED") { throw "Correction request failed" }
Post "/applications/$($application.id)/submit" @{} $citizen | Out-Null
$approved = Post "/registrar/applications/$($application.id)/approve" @{} $registrar
if ($approved.status -ne "APPROVED") { throw "Approval failed" }
$certificate = Invoke-RestMethod -Uri "$base/applications/$($application.id)/certificate" -Headers @{ Authorization = "Bearer $citizen" }
$verified = Invoke-RestMethod -Uri "$base/certificates/verify/$($certificate.verificationCode)"
if ($verified.applicationId -ne $application.id -or -not $verified.draft) { throw "Certificate verification failed" }
Write-Host "PASS: end-to-end workflow completed for $($application.applicationNumber)"
