$ErrorActionPreference = 'Stop'
Push-Location (Split-Path -Parent $PSScriptRoot)
try {
    & .\mvnw.cmd -q dependency:build-classpath '-Dmdep.outputFile=target/database-classpath.txt' '-DincludeScope=runtime'
    if ($LASTEXITCODE -ne 0) { throw 'Could not resolve the JDBC runtime dependencies.' }
    $databaseClasspath = (Get-Content -LiteralPath 'target/database-classpath.txt' -Raw).Trim()
    $javaCommand = if ($env:JAVA_HOME) { Join-Path $env:JAVA_HOME 'bin/java.exe' } else { 'java' }
    & $javaCommand --class-path $databaseClasspath 'scripts/CheckDatabase.java'
    if ($LASTEXITCODE -ne 0) { throw 'Database verification failed; see the sanitized diagnostics above.' }
} finally {
    Pop-Location
}
