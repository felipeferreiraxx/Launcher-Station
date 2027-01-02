#requires -Version 7.3
# Run locally only after reviewing the source, workflow, CI run and its signing request.
# Never upload the vault or the local Windows account's protected data.
[CmdletBinding()]
param(
 [Parameter(Mandatory)][string]$RequestFile,
 [Parameter(Mandatory)][ValidatePattern('^[0-9a-f]{40}$')][string]$ExpectedSource,
 [Parameter(Mandatory)][ValidatePattern('^[0-9]{8,18}$')][string]$ExpectedRun,
 [string]$Vault='C:\workspace\Station-Signing'
)
Set-StrictMode -Version Latest
$ErrorActionPreference="Stop"
$pub = [IO.File]::ReadAllBytes((Join-Path $vault 'station-v1.cer'))
$cert = [System.Security.Cryptography.X509Certificates.X509Certificate2]::new($pub)
$verifier=[System.Security.Cryptography.X509Certificates.RSACertificateExtensions]::GetRSAPublicKey($cert)
$actual=[Convert]::ToHexString([System.Security.Cryptography.SHA256]::HashData($pub)).ToLowerInvariant()
if ($actual -ne 'e64fee08b7f7acbad827e18c596efeb2aadb2bf1ea41893e53fca1ab1bf057a7') { throw "Certificado diferente" }

$req=[IO.File]::ReadAllText($RequestFile) | ConvertFrom-Json -AsHashtable
if($req.repo -cne 'felipeferreiraxx/Launcher-Station' -or $req.run -cne $ExpectedRun -or $req.source -cne $ExpectedSource -or
    $req.package -cne 'app.launcherstation.mobile.station.bt3' -or $req.fp -cne $actual -or $req.items.Count -ne 2 -or
    $req.items[0].version -ne 40 -or $req.items[1].version -ne 41 -or $req.items[0].sha256 -eq $req.items[1].sha256){
    throw 'Pedido diferente do esperado'
}
function Assert-StationField([byte[]]$Bytes,[int]$At,[int]$Value) {
    if ([BitConverter]::ToInt32($Bytes,$At) -ne $Value) { throw "Campo Android v2 inesperado em $At" }
}
# Require exactly one APK digest (SHA256withRSA, 0x0103), this DER certificate and no attributes.
foreach($item in $req.items){
    if($item.sha256 -cnotmatch '^[a-f0-9]{64}$') { throw 'Identificador do APK inválido' }
    $d=[Convert]::FromBase64String($item.data)
    if($d.Length -ne 64+$pub.Length) { throw "Tamanho inesperado $($d.Length) para certificado de $($pub.Length) bytes" }
    Assert-StationField $d 0 44
    Assert-StationField $d 4 40
    Assert-StationField $d 8 259
    Assert-StationField $d 12 32
    Assert-StationField $d 48 (4+$pub.Length)
    Assert-StationField $d 52 $pub.Length
    if([Convert]::ToBase64String($d,56,$pub.Length) -cne [Convert]::ToBase64String($pub)){ throw 'Certificado diferente no APK' }
    Assert-StationField $d (56+$pub.Length) 0
    # Empty fourth field from the Android build-tools 35.0.0 V2 signer.
    Assert-StationField $d (60+$pub.Length) 0
}
if ($req.items[0].data -ceq $req.items[1].data) { throw 'Versões não podem ser idênticas' }
$private = [System.Security.Cryptography.ProtectedData]::Unprotect([IO.File]::ReadAllBytes((Join-Path $vault 'station-v1.key.dpapi')),$null,[System.Security.Cryptography.DataProtectionScope]::CurrentUser)
$rsa = [System.Security.Cryptography.RSA]::Create()
$sha = [System.Security.Cryptography.HashAlgorithmName]::SHA256
$padding = [System.Security.Cryptography.RSASignaturePadding]::Pkcs1
try {
    $num=0
    $rsa.ImportPkcs8PrivateKey($private,[ref]$num)
    if($num -ne $private.Length -or $rsa.KeySize -ne 3072){ throw 'Chave inesperada' }
} finally { [Array]::Clear($private,0,$private.Length) }

try {
    $items = foreach($item in $req.items){
        $d=[Convert]::FromBase64String($item.data)
        $sig=$rsa.SignData($d,$sha,$padding)
        if(!$verifier.VerifyData($d,$sig,$sha,$padding)){throw 'Assinatura não conferiu'}
        [ordered]@{version=$item.version;sha256=$item.sha256;signature=[Convert]::ToBase64String($sig)}
    }
    [ordered]@{repo=$req.repo;run=$req.run;source=$req.source;package=$req.package;fp=$req.fp;items=$items} | ConvertTo-Json -Depth 5 -Compress
} finally {
    $rsa.Dispose()
    $verifier.Dispose()
    $cert.Dispose()
}
