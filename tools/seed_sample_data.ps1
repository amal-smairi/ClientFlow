param(
    [string]$ApiBaseUrl = 'http://127.0.0.1:8080',
    [int]$TimeoutSeconds = 180
)

$ErrorActionPreference = 'Stop'
$ApiBaseUrl = $ApiBaseUrl.TrimEnd('/')
$endpoint = "$ApiBaseUrl/api/v1/platform/sample-data"

Write-Host 'CRM sample data loader'
Write-Host "API: $ApiBaseUrl"
Write-Host 'Sign in with a CRM administrator account. Your password is requested securely and is not saved.'

$credential = Get-Credential -Message 'CRM administrator login'
$plainPassword = [System.Net.NetworkCredential]::new('', $credential.Password).Password

try {
    $loginPayload = @{
        username = $credential.UserName
        password = $plainPassword
    } | ConvertTo-Json -Compress

    $login = Invoke-RestMethod -Method Post `
        -Uri "$ApiBaseUrl/api/auth/login" `
        -ContentType 'application/json' `
        -Body $loginPayload

    if (-not $login.token) {
        throw 'CRM login did not return an access token.'
    }
    $plainPassword = $null
    $loginPayload = $null
    $credential = $null

    $headers = @{ Authorization = "Bearer $($login.token)" }
    $status = Invoke-RestMethod -Method Get -Uri $endpoint -Headers $headers

    if ($status.status -eq 'COMPLETE' -and $status.action -eq 'CREATE') {
        Write-Host 'Sample data is already loaded for this workspace.'
        if ($status.result.counts) { $status.result.counts | Format-List }
        return
    }

    if ($status.status -in @('PENDING', 'PROCESSING')) {
        if ($status.action -ne 'CREATE') {
            throw "A sample data operation is already running: $($status.action) ($($status.status))."
        }
        Write-Host 'Resuming status checks for the existing sample data job.'
    }
    else {
        $request = @{ action = 'CREATE' } | ConvertTo-Json -Compress
        $status = Invoke-RestMethod -Method Post `
            -Uri $endpoint `
            -Headers $headers `
            -ContentType 'application/json' `
            -Body $request
        Write-Host 'Sample data job requested.'
    }

    $deadline = (Get-Date).AddSeconds($TimeoutSeconds)
    do {
        if ($status.status -eq 'COMPLETE' -and $status.action -eq 'CREATE') { break }
        if ($status.status -eq 'FAILED') {
            throw "Sample data job failed: $($status.lastError)"
        }
        if ((Get-Date) -ge $deadline) {
            throw "Timed out waiting for the sample data job. Current status: $($status.status). Run this script again to resume checking."
        }
        Start-Sleep -Seconds 3
        $status = Invoke-RestMethod -Method Get -Uri $endpoint -Headers $headers
    } while ($true)

    Write-Host 'Sample data is loaded.'
    if ($status.result.counts) { $status.result.counts | Format-List }
}
catch {
    $response = $_.Exception.Response
    if ($response -and $response.StatusCode) {
        $code = [int]$response.StatusCode
        if ($code -eq 401) { throw 'CRM sign-in failed. Check the username and password, then run the script again.' }
        if ($code -eq 403) { throw 'This account cannot load sample data. Sign in as a CRM administrator.' }
    }
    throw
}
finally {
    $plainPassword = $null
    $loginPayload = $null
    $login = $null
    $headers = $null
    $request = $null
    $credential = $null
}
