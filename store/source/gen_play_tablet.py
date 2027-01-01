# gen_tablet.py <lang>... : the phone scenes of gen_play.py for tablets. 7 inch upright (1080x1920), 10 inch sideways (1920x1080).
# Screens: c_<size>_<name>_<lang>.png. Pages: <size>_s<n>_<lang>.html
import sys
import gen_play as gen
from gen_play import D,T,TINT,board,shade,bg,wall,WALLJS
CSS=gen.CSS+"""
.tb{position:absolute;border-radius:calc(var(--w)*.045);padding:calc(var(--w)*.024);width:var(--w);background:linear-gradient(135deg,#6b7280,#15171c 14%,#0a0b0d 60%,#4b5563);box-shadow:0 0 0 3px #0008,0 60px 120px #000a,0 20px 40px #0006}
.tb div{border-radius:calc(var(--w)*.022);overflow:hidden;background:#121212}.tb img{display:block;width:100%}
.t10 .tb{border-radius:calc(var(--w)*.03);padding:calc(var(--w)*.016)}.t10 .tb div{border-radius:calc(var(--w)*.014)}"""
WIDE="""body{width:1920px;height:1080px}h1{left:84px;right:auto;width:620px;top:var(--ty);text-align:left;padding:0;z-index:8}.sub{left:88px;right:auto;width:600px;text-align:left;padding:0;font-size:34px;z-index:8}"""
def tab(img,w,x,y,rot="",z=2): return f'<div class="tb" style="--w:{w}px;left:{x}px;top:{y}px;transform:{rot or "none"};z-index:{z}"><div><img src="c_{img}.png"></div></div>'
def page(size,name,lang,body,fs):
    h,s=T[lang][name]; n=h.count("<br>")+1; wide=size=="t10"; ty=540-(n*fs*1.02+(70 if s else 0))/2; suby=(ty if wide else 104)+n*fs*1.02+26
    b=f"linear-gradient(100deg,#0b0d12 30%,{gen.mix('#0b0d12',TINT[name],.16)})" if wide else bg(name)
    open(D+f"{size}_{name}_{lang}.html","w").write(f'<!DOCTYPE html><meta charset=utf-8><style>{CSS}{WIDE if wide else ""}</style><body class="{size}" style="background:{b};--g:#ffffff08;--fs:{fs}px;--ty:{ty:.0f}px"><div class="a grid"></div>{body}<h1>{h}</h1>'+(f'<div class="sub" style="top:{suby:.0f}px">{s}</div>' if s else "")+"</body>")
ART=dict(s1="lighthouse",s3="compass",s4="samurai",s5="torii",s6="mask",s8="ship")
SCREEN=dict(s1="game",s2="map",s3="cal",s4="win",s5="edit",s6="feed",s8="random")
def p7(L):
    en=L=="en"; fs=dict(s1=104 if en else 100,s2=118,s3=122,s4=118,s5=124,s6=112,s7=150,s8=116 if en else 108)
    for k,n in SCREEN.items():
        t=tab(f"p7_{n}_{L}",900,90,440 if k in("s1","s4","s6") else 520)
        if k=="s2": back=wall(1750,8,-330,330,"linear-gradient(#0b0d12 0,#0b0d12 20%,#0b0d1299 34%,#0b0d1222 60%,#0b0d1288)"); t=tab(f"p7_map_{L}",820,130,570)+WALLJS
        else: back=board(ART[k],1500,-210,520,TINT[k],.5)+shade()
        page("p7",k,L,back+t,fs[k])
    r="".join(tab(f"p7_th-{k}_{L}",w,x,y,f"rotate({a}deg)",z) for k,w,x,y,a,z in [("theme_light",760,-300,640,-6,2),("theme_gold",760,620,640,6,2),("theme_cyberpunk",800,140,410,0,4)])
    page("p7","s7",L,shade()+r,150)
def t10(L):
    en=L=="en"; fs=dict(s1=66 if en else 62,s2=80,s3=82,s4=84,s5=88 if en else 82,s6=74,s7=108,s8=80 if en else 70)
    side='<div class="a" style="inset:0;z-index:1;background:linear-gradient(90deg,#0b0d12 30%,#0b0d1266 70%,#0b0d1299)"></div>'
    for k,n in SCREEN.items():
        t=tab(f"t10_{n}_{L}",1200,690,148)
        if k=="s2": back=wall(2300,12,-100,-260,"linear-gradient(90deg,#0b0d12 0,#0b0d12 28%,#0b0d1299 44%,#0b0d1222 70%,#0b0d1244)"); t+=WALLJS
        else: back=board(ART[k],1500,620,-210,TINT[k],.5)+side
        page("t10",k,L,back+t,fs[k])
    r="".join(tab(f"t10_th-{k}_{L}",w,x,y,f"rotate({a}deg)",z) for k,w,x,y,a,z in [("theme_retro",800,560,40,-5,2),("theme_dark",800,1190,30,5,2),("theme_light",800,560,560,4,3),("theme_gold",800,1200,570,-4,3),("theme_cyberpunk",980,760,240,0,4)])
    page("t10","s7",L,r,108 if en else 84)
if __name__=="__main__":
    for l in sys.argv[1:]: p7(l); t10(l)
