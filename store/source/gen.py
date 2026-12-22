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
def vox(n,s,x,y,rot=0,z=6,blur=0): return f'<img class="v" src="v_{n}.png" style="width:{s}px;left:{x}px;top:{y}px;z-index:{z};transform:rotate({rot}deg);{"filter:blur(%dpx)"%blur if blur else ""}">'
def cubes(seed,cols,n,z=1,box=(0,1080,380,1880),avoid=(210,870)):
    r=random.Random(seed);o=[]
    for _ in range(n):
        while True:
            x=r.uniform(box[0]-40,box[1]-20);
            if not avoid or x<avoid[0]-60 or x>avoid[1]: break
        s=r.uniform(22,64);c=r.choice(cols);y=r.uniform(box[2],box[3])
        o.append(f'<div class="a" style="z-index:{z};left:{x:.0f}px;top:{y:.0f}px;width:{s:.0f}px;height:{s:.0f}px;border-radius:{s*.16:.0f}px;background:{c};transform:rotate({r.uniform(-50,50):.0f}deg);box-shadow:inset {s*.1:.0f}px {s*.1:.0f}px 0 #ffffff55,inset -{s*.1:.0f}px -{s*.1:.0f}px 0 #00000033,0 12px 20px #0004"></div>')
    return "".join(o)
T={"en":dict(
 s1=("Solve the clues.<br>Reveal the picture.",""),s2=("1,500 levels.<br>1,500 pictures.","100 chapters to explore"),s3=("A new puzzle<br>every day","Keep your streak alive"),
 s4=("No mistakes?<br>Three stars.",""),s5=("Draw your<br>own puzzles","Nonocraft checks they can be solved"),s6=("Share them.<br>Let others solve.",""),
 s7=("Make it yours","Some themes are part of Pro"),s8=("No internet?<br>Keep playing.","Random puzzles that never run out"),
 f=("Solve the clues.","Reveal the picture.")),
"tr":dict(
 s1=("İpuçlarını çöz.<br>Resmi ortaya çıkar.",""),s2=("1.500 seviye.<br>1.500 resim.","Keşfedilecek 100 bölüm"),s3=("Her gün yeni<br>bir bulmaca","Serini sakın bozma"),
 s4=("Hatasız çöz,<br>üç yıldızı kap",""),s5=("Kendi<br>bulmacanı çiz","Çözülebilir mi, anında gör"),s6=("Paylaş,<br>başkaları çözsün",""),
 s7=("Tarzını seç","Bazı temalar Pro'ya dahil"),s8=("İnternet yok mu?<br>Oynamaya devam.","Hiç bitmeyen rastgele bulmacalar"),
 f=("İpuçlarını çöz.","Resmi ortaya çıkar."))}
def page(name,lang,bg,body,key,fs=112,g="#ffffff12",ink="#fff",suby=None,extra="",glow=""):
    h,s=T[lang][key]; lines=h.count("<br>")+1; suby=suby or 104+lines*fs*1.02+26
    open(D+f"{name}_{lang}.html","w").write(f'<!DOCTYPE html><meta charset=utf-8><style>{CSS}{extra}</style><body style="background:{bg};--g:{g};--fs:{fs}px;color:{ink}"><div class="a grid"></div>{glow}{body}<h1>{h}</h1>'+(f'<div class="sub" style="top:{suby:.0f}px">{s}</div>' if s else "")+"</body>")
def glow(c,x,y,s,o=1): return f'<div class="a" style="left:{x-s/2:.0f}px;top:{y-s/2:.0f}px;width:{s}px;height:{s}px;background:radial-gradient(circle,{c},transparent 68%);opacity:{o}"></div>'
def build(L):
    lw=104 if L=="en" else 100
    page("s1",L,"linear-gradient(170deg,#5b21b6,#3b1390 45%,#1a0b4d)",phone(f"lion_{L}",800,140,742)+vox("lion",1130,-25,262)+cubes(3,["#facc15","#92400e","#fbbf24"],16,box=(0,1080,900,1850),avoid=(130,900)),"s1",lw,glow=glow("#c084fc",540,800,1300,.75))
    wall='<div class="a" style="inset:0;perspective:1300px;z-index:0"><div id="w" class="a" style="left:-420px;top:-180px;width:1960px;display:grid;grid-template-columns:repeat(10,1fr);gap:22px;transform:rotateX(26deg) rotateZ(-12deg)"></div></div><div class="a" style="inset:0;background:linear-gradient(#07130d 0,#07130df5 21%,#07130dcc 28%,#07130d22 42%,#07130d11 80%,#07130dbb)"></div>'
    js="<script>const A="+open(D+"wall.json").read()+";for(const g of A){const n=g.length,c=document.createElement('canvas');c.width=c.height=n*10;c.style.cssText='width:100%;border-radius:18px;background:#e5e7eb;box-shadow:0 14px 24px #0008';const x=c.getContext('2d');g.forEach((r,i)=>r.forEach((v,j)=>{if(v){x.fillStyle=v;x.fillRect(j*10,i*10,10,10)}}));document.getElementById('w').append(c)}</script>"
    page("s2",L,"#07130d",wall+phone(f"map_{L}",700,190,610)+js,"s2",118 if L=="en" else 118,g="#0000")
    page("s3",L,"linear-gradient(170deg,#0ea5e9,#0369a1 50%,#082f49)",phone(f"cal_{L}",860,110,640)+vox("present",560,-175,1440,-4)+vox("ginger",620,575,1375,4)+cubes(8,["#f8fafc","#bae6fd","#e0f2fe"],26,avoid=(80,960)),"s3",122,glow=glow("#7dd3fc",540,760,1300,.6))
    conf=cubes(11,["#facc15","#22d3ee","#f8fafc","#fb7185","#a3e635"],46,z=3,box=(0,1080,330,1500),avoid=(200,860))
    page("s4",L,"linear-gradient(170deg,#e11d48,#9f1239 50%,#4c0519)",phone(f"win_{L}",790,145,560)+vox("samurai",690,480,1395,4)+conf,"s4",118,glow=glow("#fda4af",540,820,1300,.6))
    page("s5",L,"linear-gradient(170deg,#fde047,#facc15 45%,#f59e0b)",phone(f"edit_{L}",800,140,630)+vox("bee",720,500,1275,0)+cubes(21,["#111827","#38bdf8","#f97316","#ffffff"],16,avoid=(110,930)),"s5",124,g="#00000010",ink="#1c1503",glow=glow("#fffbeb",540,800,1300,.8))
    page("s6",L,"linear-gradient(170deg,#0d9488,#115e59 50%,#042f2e)",phone(f"feed_{L}",790,145,560)+vox("icecream",640,-190,1300,-6)+vox("whale",760,500,1290,0)+cubes(5,["#fb7185","#f9a8d4","#fdba74","#7dd3fc"],14,avoid=(110,930)),"s6",112,glow=glow("#5eead4",540,800,1300,.55))
    p="".join(phone(f"th-{k}_{L}",w,x,y,f"rotate({r}deg)",z) for k,w,x,y,r,z in [("theme_retro",560,-215,1010,-16,2),("theme_dark",560,735,1010,16,2),("theme_light",610,-70,560,-9,3),("theme_gold",610,540,560,9,3),("theme_cyberpunk",650,215,470,0,4)])
    page("s7",L,"linear-gradient(165deg,#f97316,#ec4899 45%,#7c3aed)",p+cubes(31,["#facc15","#22d3ee","#f8fafc","#ff71ce"],18,z=1,box=(0,1080,330,800),avoid=(230,800))+vox("cube",720,180,1270,0),"s7",140,glow=glow("#fde68a",540,760,1300,.6))
    clouds=vox("cloud",560,-190,430,0,1)+vox("cloud2",520,760,640,0,1)+vox("cloud2",460,-210,1180,0,1)+vox("cloud",620,690,1480,0,7)
    page("s8",L,"linear-gradient(175deg,#4338ca,#6366f1 45%,#f472b6)",clouds+phone(f"random_{L}",790,145,630)+vox("rocket",660,-190,1310,-4)+vox("balloon",430,740,640,6),"s8",116 if L=="en" else 108,glow=glow("#c7d2fe",540,800,1300,.4))
    a,b=T[L]["f"]
    FC=CSS.replace("1080px;height:1920px","1024px;height:500px")
    open(D+f"feature_{L}.html","w").write(f"""<!DOCTYPE html><meta charset=utf-8><style>{FC}</style><body style="background:linear-gradient(115deg,#1a0b4d,#5b21b6 55%,#9333ea);--g:#ffffff12"><div class="a grid" style="background-size:50px 50px"></div>{glow("#d8b4fe",760,250,760,.7)}
{vox("fox",300,440,250,-4,3)}{vox("samurai",330,735,-22,6,3)}{vox("lion",500,520,5,0,5)}{vox("rocket",250,410,-35,8,2)}{vox("bee",260,800,265,4,6)}
<div class="a" style="left:48px;top:112px;z-index:9"><div style="display:flex;align-items:center;gap:16px"><img src="logo.png" style="width:84px"><b style="font-size:66px;letter-spacing:-1px">Nono<span style="color:#00ffe0">craft</span></b></div>
<div style="font-weight:700;font-size:{40 if L=='en' else 38}px;line-height:1.16;margin-top:26px">{a}<br>{b}</div></div></body>""")
if __name__=="__main__":
    for l in sys.argv[1:]: build(l)
