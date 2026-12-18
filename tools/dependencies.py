from pathlib import Path
import hashlib
import urllib.request

file = Path(__file__).resolve().parents[1]/'libs/geckolib-forge-1.20.1-4.8.6.jar'
file.parent.mkdir(exist_ok=True)
expected = '48492c749e3ef4ed12ee4211430e51b67c4aa05ac022fe18b498686769b430b2de925966b6739d6f277fa8c25dc92028892e4e4259d90f1816ce1415cd37113e'
if not file.exists() or hashlib.sha512(file.read_bytes()).hexdigest() != expected:
    with urllib.request.urlopen('https://cdn.modrinth.com/data/8BmcQJ2H/versions/l8N3pwg6/'+file.name,timeout=120) as r:
        data = r.read()
    if hashlib.sha512(data).hexdigest() != expected:
        raise ValueError('GeckoLib SHA-512 mismatch')
    file.write_bytes(data)
print('Verified',file.name)
