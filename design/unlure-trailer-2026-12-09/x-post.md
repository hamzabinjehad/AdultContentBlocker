# X post for the trailer (cut 5, 9 Dec 2026)

Video: `unlure-trailer-x.mp4` (cut 5: 33.5 s, 1080 × 1920, 30 fps, music + sound effects). Cut 4 is kept as `unlure-trailer-x-cut4.mp4`.

Cut 5 changes: a bright, living feed in the opening (abstract, no brands, likes climbing, thumb flicks); the gold shield lands on the feed and greys it out instead of showing the block page twice; sound effects (ticks, flicks, shield hit, heartbeat, lock thunks, rising chime as the tree grows); end card lifted clear of the TikTok/Reels/X buttons; supporting lines a little larger.

Post:

    You meant to watch one video. It's 3 am.

    Some nights it's worse: the one thing you wanted to quit.

    Unlure closes it, and holds when you're weak.

    1 January.

First reply (the link goes here, not in the post):

    Get in early: unlure.app

How it was made: `index.html` draws every frame from its own time; opened through `serve.py`,
`window.trailer.frames()` posts 1,005 JPEG frames to the server; `audio.py` writes the music;
`enc.swift` (compile with swiftc) joins frames and music into the MP4.
