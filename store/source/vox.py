import json,glob,sqlite3,subprocess,sys
D="/private/tmp/claude-501/s/964667247797/scratchpad/st/"
c=sqlite3.connect([f for f in glob.glob(D+"d1/v3/d1/*/*.sqlite") if "metadata" not in f][0])
def art(lv,drop=(),w=None):
    p,g=c.execute("SELECT palette_hex,grid FROM puzzles WHERE "+("level_number=?" if isinstance(lv,int) else "daily_date=?"),(lv,)).fetchone(); p=json.loads(p);g=json.loads(g)
    return [[None if not v or p[v].upper() in drop else p[v] for v in r] for r in g]
def job(name,cells,**k):
    d=dict(out=D+"v_"+name+".png",w=1400,h=1400,cells=cells,yaw=-28,pitch=14,roll=4,depth=1.6,gap=.05,fov=28); d.update(k); return d
def render(js): json.dump(js,open(D+"jobs.json","w")); print(subprocess.run([D+"vox",D+"jobs.json"],capture_output=True,text=True).stdout)
