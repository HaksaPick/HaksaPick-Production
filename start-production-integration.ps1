# Windows PowerShell 5.1+: real shared PostgreSQL integration, never H2.
[CmdletBinding()]
param(
    [switch]$SmokeOnly,
    [switch]$PaidChat,
    [ValidateRange(1,100)][int]$DailyMaxCalls=10,
    [ValidateRange(0.44096,20.0)][double]$DailyBudgetUsd=1.0
)
$ErrorActionPreference='Stop'
$root=$PSScriptRoot
if ($SmokeOnly -and $PaidChat) { throw 'SmokeOnly does not allow paid calls.' }
function Get-Config([string[]]$Names) {
    foreach($name in $Names) {
        foreach($scope in @('Process','User')) {
            $v=[Environment]::GetEnvironmentVariable($name,$scope)
            if(-not [string]::IsNullOrWhiteSpace($v)) { return $v }
        }
    }
    return ''
}
function Read-Secret([string]$Prompt) {
    $secure=Read-Host $Prompt -AsSecureString
    $ptr=[Runtime.InteropServices.Marshal]::SecureStringToBSTR($secure)
    try { return [Runtime.InteropServices.Marshal]::PtrToStringBSTR($ptr) }
    finally { [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($ptr) }
}
$url=Get-Config @('CAMPUS_DB_URL','B_JDBC_URL')
$user=Get-Config @('CAMPUS_DB_USER','B_DB_USER')
$password=Get-Config @('CAMPUS_DB_PASSWORD','B_DB_PASSWORD')
if(-not $url) { $url=Read-Host 'Supabase JDBC URL (Session pooler port 5432, sslmode=require)' }
if(-not $user) { $user=Read-Host 'Supabase restricted DB user (haksapick_b or haksapick_b.<project-ref>)' }
if(-not $password) { $password=Read-Secret 'Supabase DB password' }
$project='rvodfcmygatyxgxqmsoo'
$validDirect=$url -match ('^jdbc:postgresql://db\.'+$project+'\.supabase\.co:5432/postgres(?:\?|$)') -and $user -eq 'haksapick_b'
$validPooler=$url -match '^jdbc:postgresql://[a-z0-9.-]+\.pooler\.supabase\.com:5432/postgres(?:\?|$)' -and $user -eq ('haksapick_b.'+$project)
if((-not ($validDirect -or $validPooler)) -or $url -notmatch '[?&]sslmode=(require|verify-ca|verify-full)(&|$)' -or $url -match '[?&](user|password|sslpassword)=' -or -not $password) {
    throw 'Use the existing HaksaPick restricted PostgreSQL role, correct project and TLS session connection. No H2 fallback; do not use postgres/admin credentials.'
}
$apiKey=''
if($PaidChat) {
    $apiKey=Get-Config @('ANTHROPIC_API_KEY')
    if(-not $apiKey) { $apiKey=Read-Secret 'Claude API key' }
    if(-not $apiKey) { throw 'Claude API key is required for PaidChat.' }
}
$token=[guid]::NewGuid().ToString('N')+[guid]::NewGuid().ToString('N')
$db=@{CAMPUS_DB_URL=$url;CAMPUS_DB_USER=$user;CAMPUS_DB_PASSWORD=$password}
$common=@{HAKSAPICK_PAID_ENABLED='0';HAKSAPICK_RECOMMENDATION_ENABLED='0';B_RECOMMENDATION_WORKER_ENABLED='false'}
$server=@{HAKSAPICK_CORE_INTERNAL_TOKEN=$token;B_CORE_URL='http://127.0.0.1:18000/internal/haksapick/interpret';B_CORE_RANK_URL='http://127.0.0.1:18000/internal/haksapick/rank';B_CORE_RECOMMEND_URL='http://127.0.0.1:18000/internal/haksapick/recommend'}
# Temporarily isolate sensitive config. Restore the caller's environment on exit.
$sensitive=@('ANTHROPIC_API_KEY','B_JDBC_URL','B_DB_USER','B_DB_PASSWORD','CAMPUS_DB_URL','CAMPUS_DB_USER','CAMPUS_DB_PASSWORD','HAKSAPICK_CORE_INTERNAL_TOKEN')
function Invoke-Isolated([hashtable]$Values,[scriptblock]$Action) {
    $names=@($sensitive)+@($common.Keys)+@($Values.Keys)
    $before=@{}
    foreach($name in ($names | Select-Object -Unique)) {
        $before[$name]=[Environment]::GetEnvironmentVariable($name,'Process')
        [Environment]::SetEnvironmentVariable($name,$null,'Process')
    }
    try {
        foreach($name in $common.Keys) {[Environment]::SetEnvironmentVariable($name,$common[$name],'Process')}
        foreach($name in $Values.Keys) {[Environment]::SetEnvironmentVariable($name,[string]$Values[$name],'Process')}
        & $Action
    } finally {
        foreach($name in $before.Keys) {[Environment]::SetEnvironmentVariable($name,$before[$name],'Process')}
    }
}
# EncodedCommand preserves nested Gradle argument quoting on Windows PowerShell 5.1.
function Start-ServiceWindow([string]$Directory,[string]$Command) {
    $encoded=[Convert]::ToBase64String([Text.Encoding]::Unicode.GetBytes($Command))
    Start-Process powershell.exe -WorkingDirectory (Join-Path $root $Directory) -ArgumentList '-NoProfile','-NoExit','-EncodedCommand',$encoded
}
function Assert-PortFree([int]$Port) {
    if(Get-NetTCPConnection -State Listen -LocalPort $Port -ErrorAction SilentlyContinue) {
        throw "Port $Port is already in use. Stop the previous server first."
    }
}
if(-not $SmokeOnly) { 18000,18080,5175 | ForEach-Object { Assert-PortFree $_ } }
Write-Host 'Verifying shared Supabase read/write/rollback under the restricted role...'
Invoke-Isolated ($db+@{HAKSAPICK_RUN_SHARED_DB_SMOKE='1'}) {
    Push-Location (Join-Path $root 'backend')
    try {
        & .\gradlew.bat test --tests 'com.haksapick.SharedDatabaseRollbackTest' --rerun-tasks --console=plain
        if($LASTEXITCODE -ne 0) { throw 'Shared DB rollback test failed. Servers were not started.' }
        $report='build\test-results\test\TEST-com.haksapick.SharedDatabaseRollbackTest.xml'
        if(-not (Test-Path $report)) { throw 'Shared DB test report missing.' }
        [xml]$result=Get-Content $report -Raw
        if([int]$result.testsuite.tests -lt 1 -or [int]$result.testsuite.skipped -ne 0 -or [int]$result.testsuite.failures -ne 0 -or [int]$result.testsuite.errors -ne 0) {
            throw 'Shared DB test did not actually pass.'
        }
    } finally { Pop-Location }
}
Write-Host 'PASS: real PostgreSQL read/write/rollback test.' -ForegroundColor Green
if($SmokeOnly) { return }
$core=@{HAKSAPICK_CORE_INTERNAL_TOKEN=$token;HAKSAPICK_BUDGET_LEDGER_PATH=(Join-Path $root '.runtime\ai-budget.sqlite3');HAKSAPICK_DAILY_MAX_CALLS=[string]$DailyMaxCalls;HAKSAPICK_DAILY_BUDGET_USD=$DailyBudgetUsd.ToString([Globalization.CultureInfo]::InvariantCulture)}
if($PaidChat) { $core.HAKSAPICK_PAID_ENABLED='1';$core.ANTHROPIC_API_KEY=$apiKey }
Invoke-Isolated $core {
    Start-ServiceWindow 'core' 'poetry run uvicorn app.main:app --host 127.0.0.1 --port 18000'
}
Invoke-Isolated ($db+$server) {
    Start-ServiceWindow 'backend' '.\gradlew.bat bootRun --args="--spring.profiles.active=dev,supabase --server.address=127.0.0.1 --server.port=18080"'
}
Invoke-Isolated @{CAMPUS_BACKEND_URL='http://127.0.0.1:18080'} {
    Start-ServiceWindow 'frontend' 'npm run dev -- --host 127.0.0.1 --port 5175 --strictPort'
}
Write-Host 'Open http://127.0.0.1:5175/tools/haksapick/ after all three servers start.'
Write-Host 'Shared DB + local guest auth; writes persist. Recommendation worker is OFF to protect other users and control costs.'
if($PaidChat){Write-Host "Claude chat enabled: max $DailyMaxCalls calls / USD $DailyBudgetUsd per Core process per KST day."}
else{Write-Host 'Claude is disabled. Use -PaidChat for a bounded real chat session.'}
