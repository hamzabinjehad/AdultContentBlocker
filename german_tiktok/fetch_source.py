from pathlib import Path
import json
from urllib.parse import urlencode
from urllib.request import Request, urlopen

ROOT = Path(__file__).resolve().parent
SOURCE = ROOT / "source"
SOURCE.mkdir(parents=True, exist_ok=True)
POST_URL = "https://www.tiktok.com/@dontobjectifyus/photo/7461788877502680362"
API_URL = "https://www.tikwm.com/api/?" + urlencode({"url": POST_URL})


def download(url: str, destination: Path) -> None:
    request = Request(url, headers={"User-Agent": "Mozilla/5.0"})
    with urlopen(request, timeout=45) as response:
        destination.write_bytes(response.read())


with urlopen(Request(API_URL, headers={"User-Agent": "Mozilla/5.0"}), timeout=45) as response:
    payload = json.load(response)

if payload.get("code") != 0:
    raise RuntimeError(payload)

data = payload["data"]
(SOURCE / "metadata.json").write_text(json.dumps(data, ensure_ascii=False, indent=2), encoding="utf-8")

for index, url in enumerate(data["images"], start=1):
    destination = SOURCE / f"slide-{index:02d}.jpg"
    download(url, destination)
    print(f"Downloaded {destination.name}: {destination.stat().st_size} bytes")

if data.get("music"):
    destination = SOURCE / "music.mp3"
    download(data["music"], destination)
    print(f"Downloaded {destination.name}: {destination.stat().st_size} bytes")
