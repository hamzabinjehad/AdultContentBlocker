#!/bin/zsh
# Makes the 10 photos with the free public FLUX.1-schnell space (no account). Usage: zsh gen.sh
cd "$(dirname "$0")"
B=https://black-forest-labs-flux-1-schnell.hf.space/gradio_api
S="Cinematic documentary photograph, square, film grain, muted natural colours, realistic, moody, no text, no logos."
P=(
"A dark desk at 2 a.m. seen from above: a laptop whose screen is just bright blank glowing light, a hand on the trackpad, an empty can, cables. $S"
"A young man lying on the floor of a dark room staring blankly at the ceiling, a phone glowing face up beside his head, flat empty expression. $S"
"An empty child's bedroom at dusk: a small school backpack, a small bicycle, toys on a shelf, and a smartphone glowing on the bed. No people. $S"
"A young man running alone on a misty forest path at sunrise, seen from behind, soft golden light through the trees. $S"
"An old thick medical reference book lying open on a wooden desk under a warm lamp, reading glasses on the page, blurred unreadable page. $S"
"A crowded night subway carriage where everyone is lit blue by their phones, and one young man in the middle looks up from his. $S"
"An hourglass on a windowsill at night, sand running, blurred city lights outside the window. $S"
"A tired young man at an office desk in harsh morning daylight, head resting on his hand, eyes half closed, a large coffee cup. $S"
"Close-up of two people's hands almost touching across a small cafe table, warm afternoon light, two coffee cups. No faces. $S"
"A young man standing alone at a large window at grey dawn, seen from behind, hands in pockets, a quiet empty apartment. $S"
)
for i in {1..10}; do
  [ -f "photo$i.webp" ] && continue
  body=$(python3 -c 'import json,sys;print(json.dumps({"data":[sys.argv[1],0,True,1024,1024,4]}))' "${P[$i]}")
  id=$(curl -s -m 60 -X POST $B/call/infer -H 'Content-Type: application/json' -d "$body" | python3 -c 'import sys,json;print(json.load(sys.stdin)["event_id"])')
  url=$(curl -s -m 180 $B/call/infer/$id | grep '^data: \[' | python3 -c 'import sys,json;print(json.loads(sys.stdin.read()[6:])[0]["url"])')
  curl -s -m 60 -o photo$i.webp "$url" && echo "photo$i ok"
done
