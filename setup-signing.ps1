$ErrorActionPreference = 'Stop'
# Run once on your Windows PC with JDK 17 keytool on PATH.
$key = Join-Path $env:USERPROFILE 'YouTubeTV-release.jks'
if (Test-Path $key) { throw "Key already exists: $key. Do not overwrite it." }
$pw = Read-Host 'Choose a strong keystore password (also used for key)' -AsSecureString
$ptr = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($pw)
try {
  $plain = [Runtime.InteropServices.Marshal]::PtrToStringBSTR($ptr)
  & keytool -genkeypair -v -keystore $key -storetype JKS -alias youtubetv -keyalg RSA -keysize 2048 -validity 10000 -storepass $plain -keypass $plain -dname 'CN=YouTube TV'
  if ($LASTEXITCODE -ne 0) { throw 'keytool failed' }
  Write-Host "Key saved: $key. Back it up securely; never commit it."
  Write-Host 'Set these GitHub Actions repository secrets:'
  Write-Host 'ANDROID_KEY_ALIAS = youtubetv'
  Write-Host 'ANDROID_KEYSTORE_PASSWORD and ANDROID_KEY_PASSWORD = the password you chose'
  Write-Host 'ANDROID_KEYSTORE_B64 = base64 of the keystore (copied to clipboard now)'
  [Convert]::ToBase64String([IO.File]::ReadAllBytes($key)) | Set-Clipboard
  & keytool -list -v -keystore $key -alias youtubetv -storepass $plain
} finally {
  [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($ptr)
  $plain = $null
}
