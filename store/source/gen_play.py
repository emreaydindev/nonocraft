import json,random,sys,os
D="/private/tmp/claude-501/s/964667247797/scratchpad/st/"
CSS="""@font-face{font-family:C;src:url(chakra_petch_bold.ttf);font-weight:700}@font-face{font-family:C;src:url(chakra_petch_medium.ttf);font-weight:500}
*{box-sizing:border-box;margin:0;padding:0}body{width:1080px;height:1920px;overflow:hidden;position:relative;font-family:C;-webkit-font-smoothing:antialiased;color:#fff}
.a{position:absolute}.grid{inset:0;background-image:linear-gradient(var(--g) 2px,transparent 2px),linear-gradient(90deg,var(--g) 2px,transparent 2px);background-size:90px 90px;background-position:-1px 44px}
h1{position:absolute;left:0;right:0;top:104px;text-align:center;font-weight:700;font-size:var(--fs,112px);line-height:1.02;letter-spacing:-1.5px;padding:0 50px;z-index:5}
.sub{position:absolute;left:0;right:0;text-align:center;font-weight:500;font-size:43px;line-height:1.25;padding:0 90px;opacity:.88;z-index:5}
.ph{position:absolute;border-radius:calc(var(--w)*.125);padding:calc(var(--w)*.021);width:var(--w);background:linear-gradient(135deg,#6b7280,#15171c 18%,#0a0b0d 60%,#4b5563);box-shadow:0 0 0 3px #0008,0 60px 120px #000a,0 20px 40px #0006}
.ph div{border-radius:calc(var(--w)*.105);overflow:hidden;border:calc(var(--w)*.012) solid #050506;background:#121212}.ph img{display:block;width:100%}
.v{position:absolute;filter:drop-shadow(0 46px 38px rgba(0,0,0,.42))}"""
def phone(img,w,x,y,rot="",z=2): return f'<div class="ph" style="--w:{w}px;left:{x}px;top:{y}px;transform:{rot or "none"};z-index:{z}"><div><img src="c_{img}.png"></div></div>'
T={"en":dict(
 s1=("Solve the clues.<br>Reveal the picture.",""),s2=("1,500 levels.<br>1,500 pictures.","100 chapters to explore"),s3=("A new puzzle<br>every day","Keep your streak alive"),
 s4=("No mistakes?<br>Three stars.",""),s5=("Draw your<br>own puzzles","Nonocraft checks they can be solved"),s6=("Share them.<br>Let others solve.",""),
 s7=("Make it yours",""),s8=("No internet?<br>Keep playing.","Random puzzles that never run out"),
 f=("Solve the clues.","Reveal the picture.")),
"tr":dict(
 s1=("İpuçlarını çöz.<br>Resmi ortaya çıkar.",""),s2=("1.500 seviye.<br>1.500 resim.","Keşfedilecek 100 bölüm"),s3=("Her gün yeni<br>bir bulmaca","Serini bozma"),
 s4=("Hatasız çöz,<br>üç yıldızı kap",""),s5=("Kendi<br>bulmacanı çiz","Çözülebilir mi, anında gör"),s6=("Paylaş,<br>başkaları çözsün",""),
 s7=("Tarzını seç",""),s8=("İnternet yok mu?<br>Oynamaya devam.","Hiç bitmeyen rastgele bulmacalar"),
 f=("İpuçlarını çöz.","Resmi ortaya çıkar."))}
def page(name,lang,bg,body,key,fs=112,g="#ffffff12",ink="#fff",suby=None,extra="",glow=""):
    h,s=T[lang][key]; lines=h.count("<br>")+1; suby=suby or 104+lines*fs*1.02+26
    open(D+f"{name}_{lang}.html","w").write(f'<!DOCTYPE html><meta charset=utf-8><style>{CSS}{extra}</style><body style="background:{bg};--g:{g};--fs:{fs}px;color:{ink}"><div class="a grid"></div>{glow}{body}<h1>{h}</h1>'+(f'<div class="sub" style="top:{suby:.0f}px">{s}</div>' if s else "")+"</body>")
def glow(c,x,y,s,o=1): return f'<div class="a" style="left:{x-s/2:.0f}px;top:{y-s/2:.0f}px;width:{s}px;height:{s}px;background:radial-gradient(circle,{c},transparent 68%);opacity:{o}"></div>'
ART=json.load(open(D+"art_play.json"))
def lum(h): r,g,b=(int(h[k:k+2],16)/255 for k in(1,3,5)); return .3*r+.59*g+.11*b
def mix(a,b,t): return "#%02x%02x%02x"%tuple(round(int(a[k:k+2],16)*(1-t)+int(b[k:k+2],16)*t) for k in(1,3,5))
def board(n,w,x,y,tint=None,o=1,gap=.07,r=.12,z=0,extra=""):
    """A level picture as flat cells; with a tint it becomes a quiet one-colour backdrop."""
    g=ART[n]; N=len(g); dark="#0b0d12"
    f=lambda v: mix(dark,tint,.06+.6*lum(v)) if tint else v
    cells="".join(f'<rect x="{c+gap/2}" y="{a+gap/2}" width="{1-gap}" height="{1-gap}" rx="{r}" fill="{f(v)}"/>' for a,row in enumerate(g) for c,v in enumerate(row))
    return f'<svg class="a" viewBox="0 0 {N} {N}" style="left:{x}px;top:{y}px;width:{w}px;height:{w}px;opacity:{o};z-index:{z};{extra}">{cells}</svg>'
# One calm family: near-black ink, each slide with its own muted tint.
TINT=dict(s1="#5b86b8",s2="#6b7280",s3="#b08a52",s4="#b0565f",s5="#a8646a",s6="#5c9a90",s7="#7a75b0",s8="#6f93b0")
def bg(k): return f"linear-gradient(180deg,{mix('#0b0d12',TINT[k],.16)},#0b0d12 75%)"
def shade(a=.0,b=.55): return f'<div class="a" style="inset:0;z-index:1;background:linear-gradient(#0b0d12 0,#0b0d12ee 17%,rgba(11,13,18,{a}) 48%,rgba(11,13,18,{b}))"></div>'
WALLJS="<script>const A="+open(D+"wall_play.json").read()+";for(const g of A){const n=g.length,c=document.createElement('canvas');c.width=c.height=n*10;c.style.cssText='width:100%;border-radius:10px;filter:saturate(.72) brightness(.8)';const x=c.getContext('2d');g.forEach((r,i)=>r.forEach((v,j)=>{x.fillStyle=v;x.fillRect(j*10,i*10,9.4,9.4)}));document.getElementById('w').append(c)}</script>"
def wall(w,cols,x,y,sh): return f'<div id="w" class="a" style="left:{x}px;top:{y}px;width:{w}px;display:grid;grid-template-columns:repeat({cols},1fr);gap:18px;transform:rotate(-8deg)"></div><div class="a" style="inset:0;z-index:1;background:{sh}"></div>'
THEMES=[("theme_light",680,-210,600,-7,2),("theme_gold",680,610,600,7,2),("theme_cyberpunk",720,180,400,0,4)]
def build(L):
    en=L=="en"
    P=lambda k,body,fs: page(k,L,bg(k),body,k,fs,g="#ffffff08")
    P("s1",board("lighthouse",1500,-210,520,TINT["s1"],.55)+shade()+phone(f"game_{L}",880,100,430),104 if en else 100)
    P("s2",wall(1750,8,-330,330,"linear-gradient(#0b0d12 0,#0b0d12 20%,#0b0d1299 34%,#0b0d1222 60%,#0b0d1288)")+phone(f"map_{L}",760,160,570)+WALLJS,118)
    P("s3",board("compass",1500,-210,520,TINT["s3"],.5)+shade()+phone(f"cal_{L}",860,110,520),122)
    P("s4",board("samurai",1500,-210,520,TINT["s4"],.55)+shade()+phone(f"win_{L}",860,110,440),118)
    P("s5",board("torii",1500,-210,520,TINT["s5"],.45)+shade()+phone(f"edit_{L}",860,110,520),124)
    P("s6",board("mask",1500,-210,520,TINT["s6"],.5)+shade()+phone(f"feed_{L}",860,110,440),112)
    P("s7",shade()+"".join(phone(f"th-{k}_{L}",w,x,y,f"rotate({r}deg)",z) for k,w,x,y,r,z in THEMES),150)
    P("s8",board("ship",1500,-210,520,TINT["s8"],.5)+shade()+phone(f"random_{L}",860,110,520),116 if en else 108)
    a,b=T[L]["f"]
    FC=CSS.replace("1080px;height:1920px","1024px;height:500px")
    row="".join(board(n,w,x,y,r=.1) for n,w,x,y in [("samurai",250,520,0),("lighthouse",250,782,0),("compass",250,520,262),("pagoda",250,782,262),("ship",250,520,-262),("mask",250,782,-262),("torii",250,1044,0),("vinyl",250,1044,262)])
    open(D+f"feature_{L}.html","w").write(f"""<!DOCTYPE html><meta charset=utf-8><style>{FC}</style><body style="background:#0b0d12;--g:#ffffff08"><div class="a grid" style="background-size:50px 50px"></div><div class="a" style="inset:0;transform:rotate(-8deg) translate(-10px,30px);filter:saturate(.8) brightness(.85)">{row}</div><div class="a" style="inset:0;z-index:2;background:linear-gradient(90deg,#0b0d12 0,#0b0d12 42%,#0b0d1200 70%)"></div>
<div class="a" style="left:48px;top:118px;z-index:9"><div style="display:flex;align-items:center;gap:16px"><img src="logo.png" style="width:80px;border-radius:18px"><b style="font-size:62px;letter-spacing:-1px">Nono<span style="color:#00ffe0">craft</span></b></div>
<div style="font-weight:700;font-size:{38 if en else 35}px;line-height:1.2;margin-top:28px">{a}<br>{b}</div></div></body>""")
if __name__=="__main__":
    for l in sys.argv[1:]: build(l)
