# gen_ios.py <lang>... : store scenes for iPhone (1080x2347 -> 1320x2868) and iPad (1080x1440 -> 2064x2752)
import sys,gen,gen_tablet as gt
from gen import D,T,phone,vox,cubes,glow
from gen_tablet import B,C,GL,YEL,WALLJS,wall
SH="linear-gradient(#07130d 0,#07130df5 21%,#07130dcc 28%,#07130d22 42%,#07130d11 80%,#07130dbb)"
def page(size,name,lang,body,fs,g="#ffffff12",ink="#fff",top=150):
    W,H=(1080,2347) if size=="ip" else (1080,1440)
    h,s=T[lang][name];n=h.count("<br>")+1
    light=glow(GL[name][0],540,H*.44,1400,GL[name][1]) if name in GL else ""
    x=f"body{{height:{H}px}}h1{{top:{top}px}}.sub{{font-size:{43 if size=='ip' else 36}px}}"
    open(D+f"{size}_{name}_{lang}.html","w").write(f'<!DOCTYPE html><meta charset=utf-8><style>{gt.CSS}{x}</style><body style="background:{B[name]};--g:{g};--fs:{fs}px;color:{ink}"><div class="a grid"></div>{light}{body}<h1>{h}</h1>'+(f'<div class="sub" style="top:{top+n*fs*1.02+24:.0f}px">{s}</div>' if s else "")+"</body>")
def ip(L):
    en=L=="en";t=lambda n,w,x,y:phone(f"ip_{n}_{L}",w,x,y);P=lambda k,b,fs,**e:page("ip",k,L,b,fs,**e)
    P("s1",t("lion",820,130,850)+vox("lion",1130,-25,350)+cubes(3,C["s1"],18,box=(0,1080,1000,2280),avoid=(130,900)),104 if en else 100)
    P("s2",wall(2100,10,-480,-160,SH)+t("map",760,160,700)+WALLJS,118,g="#0000")
    P("s3",t("cal",880,100,720)+vox("present",580,-185,1840,-4)+vox("ginger",640,570,1770,4)+cubes(8,C["s3"],28,box=(0,1080,380,2300),avoid=(80,960)),122)
    P("s4",t("win",850,115,640)+vox("samurai",720,470,1770,4)+cubes(11,C["s4"],52,z=3,box=(0,1080,400,1900),avoid=(200,860)),118)
    P("s5",t("edit",850,115,730)+vox("bee",720,500,1690,0)+cubes(21,C["s5"],18,box=(0,1080,420,2300),avoid=(110,930)),124,**YEL)
    P("s6",t("feed",850,115,640)+vox("icecream",640,-190,1720,-6)+vox("whale",740,510,1720,0)+cubes(5,C["s6"],16,box=(0,1080,420,2300),avoid=(110,930)),112)
    P("s8",vox("cloud",560,-190,520,0,1)+vox("cloud2",520,760,760,0,1)+vox("cloud2",460,-210,1450,0,1)+vox("cloud",620,690,1900,0,7)+t("random",850,115,730)+vox("rocket",660,-190,1720,-4)+vox("balloon",420,760,760,6),116 if en else 108)
def pad(L):
    en=L=="en";t=lambda n,w,x,y:gt.tab(f"pad_{n}_{L}",w,x,y);P=lambda k,b,fs,**e:page("pad",k,L,b,fs,top=66,**e);bx=(0,1080,330,1400);av=(70,960)
    P("s1",t("lion",840,120,560)+vox("lion",760,160,215)+cubes(3,C["s1"],14,box=(0,1080,500,1400),avoid=av),92 if en else 88)
    P("s2",wall(1960,10,-420,-260,SH)+t("map",820,130,400)+WALLJS,100,g="#0000")
    P("s3",t("cal",860,110,400)+vox("present",380,-120,1070,-4)+vox("ginger",440,690,1030,4)+cubes(8,C["s3"],20,box=bx,avoid=av),100)
    P("s4",t("win",860,110,350)+vox("samurai",480,640,990,4)+cubes(11,C["s4"],36,z=3,box=(0,1080,300,1200),avoid=(150,900)),100)
    P("s5",t("edit",860,110,400)+vox("bee",420,710,1040,0)+cubes(21,C["s5"],14,box=bx,avoid=av),102,**YEL)
    P("s6",t("feed",860,110,350)+vox("icecream",400,-140,1050,-6)+vox("whale",460,690,1060,0)+cubes(5,C["s6"],12,box=bx,avoid=av),96)
    P("s8",vox("cloud",460,-170,330,0,1)+vox("cloud2",420,800,360,0,1)+vox("cloud",460,760,1170,0,7)+t("random",860,110,400)+vox("rocket",420,-130,1020,-4)+vox("balloon",270,850,420,6),98 if en else 90)
for l in sys.argv[1:]: ip(l);pad(l)
