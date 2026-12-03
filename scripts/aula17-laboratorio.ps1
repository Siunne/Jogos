param(
  [string]$Psql = "psql",
  [switch]$ExportarSnapshot
)

$ErrorActionPreference = "Stop"
$raiz = Split-Path $PSScriptRoot -Parent
Push-Location $raiz
$processo = $null
$schemaCriado = $false
$nomes = @("DB_TEST_URL", "DB_TEST_USERNAME", "DB_TEST_PASSWORD", "PGPASSWORD", "PGOPTIONS",
  "INITIAL_ADMIN_ENABLED", "INITIAL_ADMIN_NAME", "INITIAL_ADMIN_EMAIL", "INITIAL_ADMIN_CPF",
  "INITIAL_ADMIN_LOGIN", "INITIAL_ADMIN_PASSWORD", "AULA17_BASE_URL", "AULA17_BANCO_TESTE_CONFIRMADO",
  "AUTH_MAX_FAILED_ATTEMPTS", "AUTH_FAILURE_WINDOW", "AUTH_LOCK_DURATION",
  "SPRING_DATASOURCE_HIKARI_SCHEMA")
$anteriores = @{}
foreach ($nome in $nomes) {
  $anteriores[$nome] = [Environment]::GetEnvironmentVariable($nome, "Process")
}
try {
  $config = @{}
  if (Test-Path -LiteralPath ".env") {
    Get-Content -LiteralPath ".env" | ForEach-Object {
      if ($_ -match '^(DB_TEST_[A-Z]+)=(.*)$') { $config[$Matches[1]] = $Matches[2].Trim() }
    }
  }
  foreach ($nome in @("DB_TEST_URL", "DB_TEST_USERNAME", "DB_TEST_PASSWORD")) {
    if ($anteriores[$nome]) { $config[$nome] = $anteriores[$nome] }
  }
  $url = [uri]($config.DB_TEST_URL -replace '^jdbc:', '')
  if ($url.Scheme -ne "postgresql" -or $url.AbsolutePath -ne "/jogos_test" -or $url.UserInfo -or
      $url.Host -notin @("localhost", "127.0.0.1") -or !$config.DB_TEST_USERNAME -or
      !$config.DB_TEST_PASSWORD) {
    throw "Configure acesso local ao PostgreSQL jogos_test."
  }
  $env:PGPASSWORD = $config.DB_TEST_PASSWORD
  Remove-Item Env:PGOPTIONS -ErrorAction SilentlyContinue
  $portaBanco = if ($url.Port -gt 0) { $url.Port } else { 5432 }
  $pg = @("-X", "-w", "-h", $url.Host, "-p", $portaBanco, "-d", "jogos_test",
    "-U", $config.DB_TEST_USERNAME, "-v", "ON_ERROR_STOP=1")
  if ((& $Psql @pg -Atc 'SELECT current_database()') -ne "jogos_test" -or $LASTEXITCODE) {
    throw "O catálogo de teste não foi confirmado."
  }
  $jar = (Get-Item -LiteralPath "target/jogos-0.0.1-SNAPSHOT.jar").FullName
  $schema = "aula17_lab_" + [guid]::NewGuid().ToString("N").Substring(0, 12)
  & $Psql @pg -c "CREATE SCHEMA $schema"
  if ($LASTEXITCODE) { throw "O esquema do laboratório não foi criado." }
  $schemaCriado = $true
  $dir = (New-Item -ItemType Directory -Path (Join-Path "target" $schema)).FullName

  $listener = [Net.Sockets.TcpListener]::new([Net.IPAddress]::Loopback, 0)
  $listener.Start()
  try { $portaApp = $listener.LocalEndpoint.Port } finally { $listener.Stop() }
  $env:DB_TEST_URL = $config.DB_TEST_URL.Split('?')[0] + "?currentSchema=" + $schema
  $env:DB_TEST_USERNAME = $config.DB_TEST_USERNAME
  $env:DB_TEST_PASSWORD = $config.DB_TEST_PASSWORD
  $env:SPRING_DATASOURCE_HIKARI_SCHEMA = $schema
  $env:INITIAL_ADMIN_ENABLED = "true"
  $env:INITIAL_ADMIN_NAME = "Admin fictício Aula 17"
  $env:INITIAL_ADMIN_EMAIL = "admin.aula17@example.invalid"
  $env:INITIAL_ADMIN_CPF = "12345678909"
  $env:INITIAL_ADMIN_LOGIN = "admin.aula17"
  $env:INITIAL_ADMIN_PASSWORD = "Laboratorio-" + [guid]::NewGuid().ToString("N")
  $env:AUTH_MAX_FAILED_ATTEMPTS = "5"
  $env:AUTH_FAILURE_WINDOW = "PT15M"
  $env:AUTH_LOCK_DURATION = "PT15M"
  $env:AULA17_BASE_URL = "http://127.0.0.1:$portaApp"
  $env:AULA17_BANCO_TESTE_CONFIRMADO = "jogos_test"
  $processo = Start-Process java -WindowStyle Hidden -PassThru -ArgumentList @(
    "-jar", ('"' + $jar + '"'), "--spring.profiles.active=test", "--server.address=127.0.0.1",
    "--server.port=$portaApp", "--spring.config.additional-location=file:./src/test/resources/application-test.properties"
  ) -RedirectStandardOutput (Join-Path $dir "app.log") -RedirectStandardError (Join-Path $dir "app-erro.log")
  $limite = (Get-Date).AddSeconds(60)
  do {
    if ($processo.HasExited) { throw "A aplicação encerrou durante a inicialização." }
    $resposta = $null
    try {
      $resposta = Invoke-WebRequest -UseBasicParsing "$env:AULA17_BASE_URL/api/health" -TimeoutSec 2
    } catch {
      Start-Sleep -Milliseconds 300
    }
  } until ($resposta.StatusCode -eq 200 -or (Get-Date) -gt $limite)
  if ($resposta.StatusCode -ne 200) { throw "A aplicação de teste não ficou pronta." }
  $env:PGOPTIONS = "-c search_path=$schema"
  $confirmacao = & $Psql @pg -Atc 'SELECT current_database(), current_schema(), count(*) FROM databasechangelog'
  if ($LASTEXITCODE -or $confirmacao -ne "jogos_test|$schema|54") {
    throw "Banco, esquema ou total de changeSets divergente."
  }
  Write-Output $confirmacao
  curl.exe -fsSL "$env:AULA17_BASE_URL/v3/api-docs" -o target/aula17-openapi.json
  if ($LASTEXITCODE) { throw "OpenAPI JSON indisponível." }
  curl.exe -fsSL "$env:AULA17_BASE_URL/v3/api-docs.yaml" -o target/aula17-openapi.yaml
  if ($LASTEXITCODE) { throw "OpenAPI YAML indisponível." }
  if ($ExportarSnapshot) { Copy-Item target/aula17-openapi.yaml docs/aula-17-openapi.yaml }
  npm.cmd exec --offline --package=newman -- node scripts/aula17-newman.cjs
  $newman = $LASTEXITCODE

  $sql = @'
SELECT count(*), falhas_consecutivas, janela_iniciada_em, bloqueada_ate
FROM protecao_autenticacao GROUP BY falhas_consecutivas, janela_iniciada_em, bloqueada_ate
ORDER BY janela_iniciada_em DESC NULLS LAST;
SELECT tipo, count(*) FROM evento_seguranca GROUP BY tipo ORDER BY tipo;
SELECT id, tipo, ocorrido_em, ator_conta_id, alvo_conta_id, endereco_origem
FROM evento_seguranca ORDER BY ocorrido_em DESC, id DESC LIMIT 50;
SELECT endereco_origem, count(*) FROM evento_seguranca WHERE tipo = 'LOGIN_FALHA'
GROUP BY endereco_origem ORDER BY count(*) DESC;
'@
  & $Psql @pg -P pager=off -c $sql | Set-Content (Join-Path $dir "sql.txt") -Encoding UTF8
  if ($LASTEXITCODE) { throw "A captura SQL falhou." }
  Get-FileHash $jar, scripts/aula17-laboratorio.ps1, scripts/aula17-newman.cjs,
    scripts/aula09-schema-validator.cjs, postman/Jogos-Aula17.postman_collection.json,
    docs/aula-17-openapi.yaml | Export-Csv (Join-Path $dir "hashes.csv") -NoTypeInformation
  if ($newman) { throw "Newman encontrou falhas. Consulte o relatório sanitizado." }
} finally {
  try {
    if ($processo -and !$processo.HasExited) {
      Stop-Process -Id $processo.Id
      if (!$processo.WaitForExit(10000)) { throw "A instância de teste ainda está ativa." }
    }
    Remove-Item Env:PGOPTIONS -ErrorAction SilentlyContinue
    if ($schemaCriado -and $schema -match '^aula17_lab_[a-f0-9]{12}$') {
      & $Psql @pg -q -c "SET client_min_messages=warning; DROP SCHEMA $schema CASCADE"
      if ($LASTEXITCODE) { throw "Falha ao remover o esquema criado pelo laboratório." }
      Write-Output "Esquema temporário removido: $schema"
    }
  } finally {
    foreach ($nome in $nomes) {
      [Environment]::SetEnvironmentVariable($nome, $anteriores[$nome], "Process")
    }
    Pop-Location
  }
}
