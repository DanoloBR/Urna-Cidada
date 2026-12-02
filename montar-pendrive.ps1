param(
    [switch]$UsarJarPronto
)

$ErrorActionPreference = 'Stop'
$raizProjeto = $PSScriptRoot
$diretorioDestino = Join-Path $raizProjeto 'dist\Urna-Cidada-Pendrive'
$diretorioImagem = Join-Path $diretorioDestino 'UrnaCidada'
$diretorioStaging = Join-Path $raizProjeto 'target\usb-staging'
$caminhoJar = Join-Path $raizProjeto 'target\UrnaCidada.jar'

Push-Location $raizProjeto
try {
    if (-not $UsarJarPronto) {
        Write-Host 'Compilando e empacotando a aplicacao...'
        & mvn package
        if ($LASTEXITCODE -ne 0) {
            throw 'O Maven nao conseguiu empacotar o projeto.'
        }
    } else {
        Write-Host 'Usando o JAR existente para criar a pasta portatil...'
    }
    if (-not (Test-Path -LiteralPath $caminhoJar -PathType Leaf)) {
        throw "O JAR empacotado nao foi encontrado em $caminhoJar"
    }

    $caminhoJpackage = $null
    if ($env:JAVA_HOME) {
        $candidatoJpackage = Join-Path $env:JAVA_HOME 'bin\jpackage.exe'
        if (Test-Path -LiteralPath $candidatoJpackage -PathType Leaf) {
            $caminhoJpackage = $candidatoJpackage
        }
    }
    if (-not $caminhoJpackage) {
        $comandoJpackage = Get-Command jpackage -ErrorAction SilentlyContinue
        if ($comandoJpackage) {
            $caminhoJpackage = if ($comandoJpackage.Path) {
                $comandoJpackage.Path
            } else {
                $comandoJpackage.Source
            }
        }
    }
    if (-not $caminhoJpackage) {
        throw 'Nao encontrei jpackage. Instale um JDK 17 ou superior e configure JAVA_HOME.'
    }

    $diretorioDist = Split-Path -Parent $diretorioDestino
    New-Item -ItemType Directory -Force -Path $diretorioDist | Out-Null
    New-Item -ItemType Directory -Force -Path $diretorioDestino | Out-Null

    foreach ($alvo in @($diretorioImagem, $diretorioStaging)) {
        if (Test-Path -LiteralPath $alvo) {
            if ($alvo -eq $diretorioImagem) {
                $raizPermitida = $diretorioDestino
            } else {
                $raizPermitida = Join-Path $raizProjeto 'target'
            }
            $caminhoCompleto = (Resolve-Path -LiteralPath $alvo).Path
            $raizPermitida = (Resolve-Path -LiteralPath $raizPermitida).Path.TrimEnd('\') + '\'
            if (-not $caminhoCompleto.StartsWith($raizPermitida, [System.StringComparison]::OrdinalIgnoreCase)) {
                throw "Caminho de saida inesperado; nao vou substituir: $caminhoCompleto"
            }
            Remove-Item -LiteralPath $caminhoCompleto -Recurse -Force
        }
    }

    New-Item -ItemType Directory -Force -Path $diretorioStaging | Out-Null
    Copy-Item -LiteralPath $caminhoJar -Destination (Join-Path $diretorioStaging 'UrnaCidada.jar')

    Write-Host 'Criando aplicativo portatil com runtime Java incluido...'
    & $caminhoJpackage --type app-image --name UrnaCidada --input $diretorioStaging `
        --main-jar UrnaCidada.jar --main-class app.App --dest $diretorioDestino
    if ($LASTEXITCODE -ne 0) {
        throw 'O jpackage nao conseguiu criar o aplicativo portatil.'
    }

    Copy-Item -LiteralPath (Join-Path $raizProjeto 'Executar-Urna-Pendrive.bat') `
        -Destination (Join-Path $diretorioDestino 'Executar-Urna-Pendrive.bat') -Force

    $pastaFotosOrigem = Join-Path $raizProjeto 'src\main\resources\fotos-candidatos'
    $pastaFotosDestino = Join-Path $diretorioDestino 'fotos-candidatos'
    New-Item -ItemType Directory -Force -Path $pastaFotosDestino | Out-Null
    Copy-Item -Path (Join-Path $pastaFotosOrigem '*') -Destination $pastaFotosDestino -Recurse -Force

    $diretorioCredencialDestino = Join-Path $diretorioDestino 'credencial'
    New-Item -ItemType Directory -Force -Path $diretorioCredencialDestino | Out-Null
    @'
Para executar, copie urna-cidada.json para esta pasta credencial.
O aplicativo espera o caminho credencial\urna-cidada.json.
'@ | Set-Content -LiteralPath (Join-Path $diretorioCredencialDestino 'LEIA-ME.txt') -Encoding UTF8
    Write-Host 'A pasta credencial foi preparada vazia; a chave nao foi copiada.'

    Write-Host "Pacote pronto em: $diretorioDestino"
    Write-Host 'Copie a pasta Urna-Cidada-Pendrive inteira para o pendrive e execute Executar-Urna-Pendrive.bat.'
} finally {
    Pop-Location
}
