import math
# Rows on the painted hill, back to front: (y, xmin, xmax, path_visible) as shares of the picture.
ROWS=[(.32,.10,.90,True),(.39,.08,.92,True),(.52,.03,.97,True),(.60,.03,.97,True),(.76,.20,.80,True),(.86,.24,.78,True)]
PATH=[(.22,.53),(.30,.48),(.36,.46),(.42,.55),(.48,.61),(.55,.51),(.62,.46),(.68,.53),(.75,.56),(.85,.55),(.95,.47)]
def pathx(y):
    for (y0,x0),(y1,x1) in zip(PATH,PATH[1:]):
        if y0<=y<=y1: return x0+(x1-x0)*(y-y0)/(y1-y0)
    return .55
def size(y): return .05+.16*(y-.28)/.6   # tree width share at depth y
MAXW=.24
def slots(row, boost):
    y,a,b,path=row; s=min(size(y)*boost,MAXW*(.55+.45*(y-.3)/.56)); step=s*.72
    xs=[]; x=a+s/2
    while x<=b-s/2+1e-9:
        if not (path and abs(x-pathx(y))<s*.5+.045): xs.append(x)
        x+=step
    return [(x,y,s) for x in xs]
def layout(n):
    """n places (oldest first, today last) plus the next spot; returns list of (x,y,w) and next."""
    need=n+1
    for boost in (1.9,1.6,1.35,1.15,1.0,.85,.72,.6):
        chosen=[]
        for row in reversed(ROWS):
            chosen.insert(0,row)
            cap=sum(len(slots(r,boost)) for r in chosen)
            if cap>=need: break
        if cap>=need: break
    pts=[p for r in chosen for p in slots(r,boost)]
    # spread the places evenly over the slots, back to front
    # the frontmost places fill first: few trees stand big at the front, many reach back up the hill
    pts=pts[-need:]
    return pts[:n], pts[n] if n<len(pts) else None
