# gen_tablet.py <lang>... : the phone scenes of gen.py for tablets. 7 inch upright (1080x1920), 10 inch sideways (1920x1080).
# Screens: c_<size>_<name>_<lang>.png. Pages: <size>_s<n>_<lang>.html
import sys,re
import gen
from gen import D,T,vox,cubes,glow
CSS=gen.CSS+"""
.tb{position:absolute;border-radius:calc(var(--w)*.045);padding:calc(var(--w)*.024);width:var(--w);background:linear-gradient(135deg,#6b7280,#15171c 14%,#0a0b0d 60%,#4b5563);box-shadow:0 0 0 3px #0008,0 60px 120px #000a,0 20px 40px #0006}
.tb div{border-radius:calc(var(--w)*.022);overflow:hidden;background:#121212}.tb img{display:block;width:100%}
.t10 .tb{border-radius:calc(var(--w)*.03);padding:calc(var(--w)*.016)}.t10 .tb div{border-radius:calc(var(--w)*.014)}"""
WIDE="""body{width:1920px;height:1080px}h1{left:84px;right:auto;width:680px;top:var(--ty);text-align:left;padding:0;z-index:8}.sub{left:88px;right:auto;width:560px;text-align:left;padding:0;font-size:40px;z-index:8}"""
def tab(img,w,x,y,rot="",z=2): return f'<div class="tb" style="--w:{w}px;left:{x}px;top:{y}px;transform:{rot or "none"};z-index:{z}"><div><img src="c_{img}.png"></div></div>'
def page(size,name,lang,bg,body,fs,g="#ffffff12",ink="#fff",light="",ty=150,extra=""):
    h,s=T[lang][name]; wide=size=="t10"; h=h.replace("Tarzını seç","Tarzını<br>seç") if wide else h; n=h.count("<br>")+1; suby=(ty if wide else 104)+n*fs*1.02+26
    open(D+f"{size}_{name}_{lang}.html","w").write(f'<!DOCTYPE html><meta charset=utf-8><style>{CSS}{WIDE if wide else ""}{extra}</style><body class="{size}" style="background:{bg};--g:{g};--fs:{fs}px;--ty:{ty}px;color:{ink}"><div class="a grid"></div>{light}{body}<h1>{h}</h1>'+(f'<div class="sub" style="top:{suby:.0f}px">{s}</div>' if s else "")+"</body>")
WALLJS="<script>const A="+open(D+"wall.json").read()+";for(const g of A){const n=g.length,c=document.createElement('canvas');c.width=c.height=n*10;c.style.cssText='width:100%;border-radius:18px;background:#e5e7eb;box-shadow:0 14px 24px #0008';const x=c.getContext('2d');g.forEach((r,i)=>r.forEach((v,j)=>{if(v){x.fillStyle=v;x.fillRect(j*10,i*10,10,10)}}));document.getElementById('w').append(c)}</script>"
B=dict(s1="linear-gradient(170deg,#5b21b6,#3b1390 45%,#1a0b4d)",s2="#07130d",s3="linear-gradient(170deg,#0ea5e9,#0369a1 50%,#082f49)",s4="linear-gradient(170deg,#e11d48,#9f1239 50%,#4c0519)",s5="linear-gradient(170deg,#fde047,#facc15 45%,#f59e0b)",s6="linear-gradient(170deg,#0d9488,#115e59 50%,#042f2e)",s7="linear-gradient(165deg,#f97316,#ec4899 45%,#7c3aed)",s8="linear-gradient(175deg,#4338ca,#6366f1 45%,#f472b6)")
C=dict(s1=["#facc15","#92400e","#fbbf24"],s3=["#f8fafc","#bae6fd","#e0f2fe"],s4=["#facc15","#22d3ee","#f8fafc","#fb7185","#a3e635"],s5=["#111827","#38bdf8","#f97316","#ffffff"],s6=["#fb7185","#f9a8d4","#fdba74","#7dd3fc"],s7=["#facc15","#22d3ee","#f8fafc","#ff71ce"])
GL=dict(s1=("#c084fc",.75),s3=("#7dd3fc",.6),s4=("#fda4af",.6),s5=("#fffbeb",.8),s6=("#5eead4",.55),s7=("#fde68a",.6),s8=("#c7d2fe",.4))
YEL=dict(g="#00000010",ink="#1c1503")
def wall(w,cols,x,y,shade): return f'<div class="a" style="inset:0;perspective:1300px;z-index:0"><div id="w" class="a" style="left:{x}px;top:{y}px;width:{w}px;display:grid;grid-template-columns:repeat({cols},1fr);gap:22px;transform:rotateX(26deg) rotateZ(-12deg)"></div></div><div class="a" style="inset:0;background:{shade}"></div>'
def p7(L):
    en=L=="en"; G=lambda k:glow(GL[k][0],540,800,1300,GL[k][1]); t=lambda n,w,x,y:tab(f"p7_{n}_{L}",w,x,y); P=lambda k,b,fs,**e:page("p7",k,L,B[k],b,fs,light=G(k) if k in GL else "",**e)
    P("s1",t("lion",900,90,760)+vox("lion",980,50,262)+cubes(3,C["s1"],16,box=(0,1080,700,1850),avoid=(80,960)),104 if en else 100)
    P("s2",wall(1960,10,-420,-180,"linear-gradient(#07130d 0,#07130df5 21%,#07130dcc 28%,#07130d22 42%,#07130d11 80%,#07130dbb)")+t("map",820,130,580)+WALLJS,118,g="#0000")
    P("s3",t("cal",920,80,600)+vox("present",500,-150,1450,-4)+vox("ginger",580,600,1400,4)+cubes(8,C["s3"],26,avoid=(60,980)),122)
    P("s4",t("win",880,100,540)+vox("samurai",640,520,1400,4)+cubes(11,C["s4"],46,z=3,box=(0,1080,330,1500),avoid=(200,880)),118)
    P("s5",t("edit",900,90,610)+vox("bee",560,610,1400,0)+cubes(21,C["s5"],16,avoid=(80,960)),124,**YEL)
    P("s6",t("feed",880,100,540)+vox("icecream",540,-190,1400,-6)+vox("whale",620,590,1420,0)+cubes(5,C["s6"],14,avoid=(80,950)),112)
    r="".join(tab(f"p7_th-{k}_{L}",w,x,y,f"rotate({a}deg)",z) for k,w,x,y,a,z in [("theme_retro",640,-300,1000,-15,2),("theme_dark",640,740,1000,15,2),("theme_light",680,-170,470,-8,3),("theme_gold",680,570,470,8,3),("theme_cyberpunk",760,160,350,0,4)])
    P("s7",r+cubes(31,C["s7"],18,z=1,box=(0,1080,300,800),avoid=(230,800))+vox("cube",640,220,1330,0),150)
    P("s8",vox("cloud",560,-190,430,0,1)+vox("cloud2",520,760,520,0,1)+vox("cloud2",460,-210,1180,0,1)+vox("cloud",560,740,1540,0,7)+t("random",880,100,610)+vox("rocket",560,-170,1390,-4)+vox("balloon",370,790,560,6),116 if en else 108)
def t10(L):
    en=L=="en"; G=lambda k:glow(GL[k][0],1250,540,1500,GL[k][1]); t=lambda n,w=1180,x=690,y=165:tab(f"t10_{n}_{L}",w,x,y); P=lambda k,b,fs,**e:page("t10",k,L,B[k],b,fs,light=G(k) if k in GL else "",**e)
    cb=lambda s,k,n,z=1:cubes(s,C[k],n,z=z,box=(0,1920,20,1040),avoid=(60,1840))+cubes(s+1,C[k],n//2,z=z,box=(0,680,560,1040),avoid=None)
    P("s1",t("lion",1130,745,190)+vox("lion",800,-60,430)+cb(3,"s1",14),70 if en else 70,ty=110)
    P("s2",wall(2900,14,-420,-260,"linear-gradient(90deg,#07130d 0,#07130df5 24%,#07130dbb 38%,#07130d22 60%,#07130d44)")+t("map")+WALLJS,82,g="#0000",ty=330)
    P("s3",t("cal")+vox("present",400,10,640,-4)+vox("ginger",440,390,630,4)+cb(8,"s3",20),86,ty=150)
    P("s4",t("win")+vox("samurai",660,70,450,4)+cb(11,"s4",30,3),86,ty=130)
    P("s5",t("edit")+vox("bee",600,90,500,0)+cb(21,"s5",14),94 if en else 84,ty=110,**YEL)
    P("s6",t("feed")+vox("icecream",430,-20,560,-6)+vox("whale",560,290,590,0)+cb(5,"s6",14),72 if en else 70,ty=130)
    r="".join(tab(f"t10_th-{k}_{L}",w,x,y,f"rotate({a}deg)",z) for k,w,x,y,a,z in [("theme_retro",800,560,40,-9,2),("theme_dark",800,1190,30,9,2),("theme_light",800,560,560,8,3),("theme_gold",800,1200,570,-8,3),("theme_cyberpunk",840,850,275,0,4)])
    P("s7",r+cb(31,"s7",16)+vox("cube",600,60,440,0),112,ty=150)
    P("s8",vox("cloud",460,560 if en else 650,-60,0,1)+vox("cloud2",420,1560,-70,0,1)+vox("cloud",480,1560,800,0,7)+vox("cloud2",380,-110,840,0,1)+t("random")+vox("rocket",540,90,520,-4)+vox("balloon",300,1640,60,6),84 if en else 68,ty=120)
if __name__=="__main__":
    for l in sys.argv[1:]: p7(l); t10(l)
