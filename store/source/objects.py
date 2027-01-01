# objects.py : the grown-up 3D objects of the store pictures, cut out of level art (art_play.json) → v_<name>.png
import json,subprocess
D="/private/tmp/claude-501/s/964667247797/scratchpad/st/"
A=json.load(open(D+"art_play.json"))
def cut(n,drop,swap={}): return [[None if v in drop else swap.get(v,v) for v in r] for r in A[n]]
INK={"#000000":"#1F2937"}
def tower():
    g=cut("lighthouse",["#475569"],INK)[:17]
    for a in (14,15,16): g[a]=[v if 4<=c<=15 else None for c,v in enumerate(g[a])]
    return g
def mask():
    g=cut("mask",["#000000"],{"#CBD5E1":"#F8FAFC","#94A3B8":"#B8C4D6"})
    return [[None if v=="#E11D48" and not(r>=14 and 3<=c<=6) else v for c,v in enumerate(row)] for r,row in enumerate(g)]
def ring():
    g=cut("vinyl",["#F97316"],INK); g[0]=[None]*15; g[14]=[None]*15
    for r in g: r[0]=r[14]=None
    return g
J=[("lighthouse",tower(),dict(yaw=-24,pitch=12,roll=4,explode=.6,fit=1.5)),
   ("torii",cut("torii",["#FCDCD2","#F472B6"],INK),dict(yaw=-26,pitch=13,roll=4,fit=1.25)),
   ("compass",cut("compass",["#FBE9C6"],{"#475569":"#D9A066","#94A3B8":"#F1F5F9"}),dict(yaw=-22,pitch=10,roll=5)),
   ("mask",mask(),dict(yaw=-22,pitch=8,roll=5)),
   ("vinyl",ring(),dict(yaw=26,pitch=12,roll=-5,depth=1.1))]
out=[]
for n,c,k in J: d=dict(out=D+f"v_{n}.png",w=1400,h=1400,cells=c,depth=1.6,gap=.05,fov=28); d.update(k); out.append(d)
json.dump(out,open(D+"jobs.json","w")); print(subprocess.run([D+"vox",D+"jobs.json"],capture_output=True,text=True).stdout)
