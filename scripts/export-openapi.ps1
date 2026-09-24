[CmdletBinding()]
param(
  [Uri]$Uri = 'http://127.0.0.1:8080/v3/api-docs',
  [string]$Output
)

$ErrorActionPreference = 'Stop'

if ([string]::IsNullOrWhiteSpace($Output)) {
  $Output = Join-Path $PSScriptRoot '..\build\openapi.json'
}

$requiredPaths = @(
  '/api/auth/otp-challenges',
  '/api/auth/otp-challenges/{challengeRef}/verify',
  '/api/auth/session',
  '/api/auth/logout',
  '/api/applications/mine'
  '/api/applications/{applicationId}/evidence'
  '/api/applications/{applicationId}/evidence/{type}'
  '/api/applications/{applicationId}/declarations'
  '/api/applications/{applicationId}/submissions/latest'
  '/api/applications/{applicationId}/submissions/{submissionNumber}'
  '/api/applications/{applicationId}/submissions/{submissionNumber}/documents/{type}'
)

$document = Invoke-RestMethod -Uri $Uri -ErrorAction Stop

if ([string]::IsNullOrWhiteSpace([string]$document.openapi)) {
  throw "The OpenAPI document from $Uri does not contain an openapi version."
}

$publishedPaths = @($document.paths.psobject.Properties.Name)
foreach ($requiredPath in $requiredPaths) {
  if ($publishedPaths -notcontains $requiredPath) {
    throw "The OpenAPI document from $Uri is missing required path $requiredPath."
  }
}

$outputParent = Split-Path -Parent $Output
if ([string]::IsNullOrWhiteSpace($outputParent)) {
  throw 'Output must include a parent directory.'
}

New-Item -ItemType Directory -Force -Path $outputParent | Out-Null
$document | ConvertTo-Json -Depth 100 | Set-Content -LiteralPath $Output -Encoding utf8
