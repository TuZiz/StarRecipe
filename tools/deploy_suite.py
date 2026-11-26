"""Deploy only StarRecipe's isolated CraftEngine package, never reload CE/server."""
from pathlib import Path
import base64
import hashlib
import json
import subprocess
import uuid
import zipfile

root = Path('D:/codex/StarRecipe')
source = root / 'craftengine/starrecipe-suite'
identity = 'starrecipe-suite-' + uuid.uuid4().hex[:12]
archive = root / 'target' / (identity + '.zip')
files = sorted(p for p in source.rglob('*') if p.is_file())
assert (source / "configuration/workbench-images.yml").is_file()
manifest = {p.relative_to(source).as_posix(): hashlib.sha256(p.read_bytes()).hexdigest() for p in files}
with zipfile.ZipFile(archive,'w',zipfile.ZIP_DEFLATED) as z:
    for p in files: z.write(p, 'starrecipe-suite/' + p.relative_to(source).as_posix())
    z.writestr('deployment-manifest.json',json.dumps(manifest))
options = ['-o','BatchMode=yes','-o','IdentitiesOnly=yes','-o','ConnectTimeout=15','-i','C:/Users/32633/.ssh/id_ed25519_fishbot_deploy']
host = 'LaoZong@119.188.247.168'

def remote(script):
    encoded = base64.b64encode(script.encode('utf-16le')).decode('ascii')
    result = subprocess.run(['ssh','-p','2022',*options,host,'powershell.exe','-NoProfile','-NonInteractive','-EncodedCommand',encoded],capture_output=True,timeout=60)
    if result.returncode: raise RuntimeError(result.stderr.decode('utf-8',errors='replace') or result.stdout.decode('utf-8',errors='replace'))
    return result.stdout.decode('utf-8-sig').strip()

staging = 'D:/Purpur-deploy-staging/' + identity
remote("$ErrorActionPreference='Stop';New-Item -ItemType Directory -Path '" + staging + "' | Out-Null")
subprocess.run(['scp','-P','2022',*options,str(archive),host + ':' + staging + '/package.zip'],check=True,timeout=60,capture_output=True)
archive_hash = hashlib.sha256(archive.read_bytes()).hexdigest()
script = r"""
$ErrorActionPreference='Stop'
[Console]::OutputEncoding=New-Object Text.UTF8Encoding($false)
$staging='STAGING'
$destination='D:/Purpur-server/plugins/CraftEngine/resources/starrecipe-suite'
if(Test-Path -LiteralPath 'D:/Purpur-server/plugins/CraftEngine/resources/starrecipe-crafting'){throw 'Back up starrecipe-crafting outside CraftEngine resources before deploying the merged pack'}
if(-not(Test-Path -LiteralPath 'D:/Purpur-server/plugins/CraftEngine/resources')){throw 'Missing CraftEngine resources'}
if((Get-FileHash -LiteralPath "$staging/package.zip" -Algorithm SHA256).Hash.ToLowerInvariant() -ne 'HASH'){throw 'ZIP hash mismatch'}
Expand-Archive -LiteralPath "$staging/package.zip" -DestinationPath "$staging/unpacked"
$unpacked="$staging/unpacked/starrecipe-suite"
$manifest=Get-Content -Raw -LiteralPath "$staging/unpacked/deployment-manifest.json" | ConvertFrom-Json
foreach($entry in $manifest.PSObject.Properties){
 if((Get-FileHash -Algorithm SHA256 -LiteralPath (Join-Path $unpacked $entry.Name)).Hash.ToLowerInvariant() -ne $entry.Value){throw ('Asset hash mismatch: '+$entry.Name)}
}
$backup=$null
if(Test-Path -LiteralPath $destination){
 if((Get-Item -LiteralPath $destination).Attributes -band [IO.FileAttributes]::ReparsePoint){throw 'Refusing linked package directory'}
 $backup='D:/Purpur-deploy-backups/IDENTITY/starrecipe-suite'
 New-Item -ItemType Directory -Path (Split-Path -Parent $backup) | Out-Null
 Move-Item -LiteralPath $destination -Destination $backup
}
Move-Item -LiteralPath $unpacked -Destination $destination
@{status='installed_for_next_resource_build';target=$destination;backup=$backup;sha256='HASH';runtime_verified=$false;files=$manifest.PSObject.Properties.Name.Count}|ConvertTo-Json -Compress
""".replace('STAGING',staging).replace('IDENTITY',identity).replace('HASH',archive_hash)
output=remote(script)
result=json.loads(output.splitlines()[-1])
(root/'target/suite-skin-deployment.json').write_text(json.dumps(result,ensure_ascii=False,indent=2),encoding='utf-8')
print(json.dumps(result,ensure_ascii=False))
