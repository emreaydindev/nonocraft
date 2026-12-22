from vox import *
g=art(1366); n=len(g); W=[[v if v and v.upper() not in("#38BDF8",) else None for v in r] for r in g]
print(json.loads(c.execute("SELECT palette_hex FROM puzzles WHERE level_number=1366").fetchone()[0]))
# keep only the biggest connected piece plus the spout
from collections import deque
def comps(g):
    seen=set();o=[]
    for r in range(len(g)):
        for k in range(len(g[0])):
            if g[r][k] and (r,k) not in seen:
                q=deque([(r,k)]);seen.add((r,k));cc=[]
                while q:
                    a,b=q.popleft();cc.append((a,b))
                    for x,y in((a+1,b),(a-1,b),(a,b+1),(a,b-1)):
                        if 0<=x<len(g) and 0<=y<len(g[0]) and g[x][y] and (x,y) not in seen: seen.add((x,y));q.append((x,y))
                o.append(cc)
    return o
big=max(comps(W),key=len); keep=set(big); W=[[W[r][k] if (r,k) in keep and r<17 else None for k in range(n)] for r in range(n)]
# fill holes: empty cells the outside cannot reach become belly colour
out=set();q=deque((r,k) for r in range(-1,n+1) for k in range(-1,n+1) if r in(-1,n) or k in(-1,n)); out|=set(q)
while q:
    r,k=q.popleft()
    for x,y in((r+1,k),(r-1,k),(r,k+1),(r,k-1)):
        if 0<=x<n and 0<=y<n and not W[x][y] and (x,y) not in out: out.add((x,y));q.append((x,y))
W=[[W[r][k] or (None if (r,k) in out else "#CBD5E1") for k in range(n)] for r in range(n)]
C=["...####.....","..######.##.",".##########.","############","############",".##########."]
C=[[("#FFFFFF" if ch=="#" else None) for ch in r] for r in C]
C2=["..###....",".######..","#########",".#######."]
C2=[[("#FFFFFF" if ch=="#" else None) for ch in r] for r in C2]
render([job("whale",W,yaw=22,roll=-3),job("cloud",C,yaw=-14,pitch=10,roll=0,depth=1.8),job("cloud2",C2,yaw=16,pitch=10,roll=0,depth=1.8)])
