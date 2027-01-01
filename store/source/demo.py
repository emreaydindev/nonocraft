import sqlite3,glob,sys,json,uuid,datetime as dt
import os; D=os.environ["SHOTS_DIR"]+"/"  # working folder; d1/ = local database made with the migrations
db=[f for f in glob.glob(D+"d1/v3/d1/*/*.sqlite") if "metadata" not in f][0]
c=sqlite3.connect(db,timeout=20); q=c.execute
lang=sys.argv[2] if len(sys.argv)>2 else "en"
DIFF="CASE WHEN size<=10 THEN 'easy' WHEN size<=15 THEN 'medium' ELSE 'hard' END"
def ago(h): return (dt.datetime.utcnow()-dt.timedelta(hours=h)).strftime("%Y-%m-%d %H:%M:%S")
if sys.argv[1]=="base":
    q("INSERT OR IGNORE INTO users(id,email,username,password_hash) VALUES('system','system@local.invalid','Nonocraft','x')")
    q("DELETE FROM puzzles")
    q(f"""INSERT INTO puzzles(id,title,title_tr,description,user_id,size,palette_hex,grid,type,is_solvable,is_public,difficulty,level_number,daily_date,ai_generated,origin,curated,created_at)
      SELECT CASE WHEN kind='level' THEN printf('level-%03d',level_number) ELSE id END,title,title_tr,'','system',size,palette_hex,grid,kind,1,1,{DIFF},level_number,daily_date,0,'hand',1,'2026-12-01 00:00:00' FROM seed_items""")
V=sys.argv[-1] if sys.argv[-1].startswith("v") else ""
P=[ # creator, level art, en, tr, hours, likes ; 0 is the game slide, 1 the win slide
 ("pixelmira",1308,"Storm lighthouse","Fırtınada fener",30,1),("sudelune",608,"Samurai helmet","Samuray miğferi",33,1),
 ("kaan.piksel",1195,"Phantom's mask","Hayaletin maskesi",2,9),
 ("noirgrid",1009,"Chess knight","Satranç atı",15,4),
 ("grid.otter",1085,"Gramophone","Gramofon",16,4),
 ("sudelune",1086,"Box camera","Kutu kamera",5,7),
 ("noirgrid",1311,"Tall ship","Yelkenli",13,5),
 ("pixelmira",601,"Torii gate","Torii kapısı",18,4),
 ("kaan.piksel",1081,"Typewriter","Daktilo",22,3)]
if sys.argv[1] in("base","lang"):
    q("DELETE FROM puzzles WHERE type='community'")
    U={}
    for i,u in enumerate(dict.fromkeys(p[0] for p in P)):
        U[u]="demo-"+u; av=[1232,1036,1306,857,265][i]
        q("INSERT OR IGNORE INTO users(id,email,username,password_hash,email_verified,stars) VALUES(?,?,?,'x',1,?)",(U[u],u+"@example.com",u,300-i*40))
        q("UPDATE users SET avatar_puzzle_id=(SELECT id FROM puzzles WHERE level_number=?) WHERE id=?",(av,U[u]))
    for i,(u,lv,en,tr,h,l) in enumerate(P):
        r=q("SELECT size,palette_hex,grid FROM puzzles WHERE level_number=?",(lv,)).fetchone()
        q(f"INSERT INTO puzzles(id,title,description,user_id,size,palette_hex,grid,type,is_solvable,is_public,difficulty,likes_count,origin,created_at) VALUES(?,?,'',?,?,?,?,'community',1,1,'medium',?,'hand',?)",(f"post-{lang}{V}-{i}",tr if lang=="tr" else en,U[u],*r,l,ago(h)))
if sys.argv[1]=="player":
    name,level=sys.argv[3],int(sys.argv[4]); uid=q("SELECT id FROM users WHERE username=?",(name,)).fetchone()[0]
    q("UPDATE users SET is_premium=1,premium_expires_at=NULL,email_verified=1,stars=?,crystals=5,hints=12,streak_count=21,streak_freezes=1,last_streak_date='2026-12-31',locale=?,avatar_puzzle_id=(SELECT id FROM puzzles WHERE level_number=608) WHERE id=?",(level*5,lang,uid))
    cols=[r[1] for r in q("PRAGMA table_info(puzzle_completions)")]; print(cols)
    q("DELETE FROM puzzle_completions WHERE user_id=?",(uid,)); q("DELETE FROM daily_completions WHERE user_id=?",(uid,))
    for pid,lv in q("SELECT id,level_number FROM puzzles WHERE level_number<? AND type='level'",(level,)).fetchall():
        row={"id":str(uuid.uuid4()),"user_id":uid,"puzzle_id":pid,"time_seconds":180,"lives_remaining":3,"hints_used":0,"best_rating":2 if lv%6==2 else 3,"best_mode":"classic","ranking_stars":6}
        row={k:v for k,v in row.items() if k in cols}
        q(f"INSERT INTO puzzle_completions({','.join(row)}) VALUES({','.join('?'*len(row))})",list(row.values()))
    for pid,d in q("SELECT id,daily_date FROM puzzles WHERE type='daily' AND daily_date>='2026-10-01' AND daily_date<'2027-01-01'").fetchall():
        if d[5:] in("10-02","10-04","10-06","10-08","10-11","10-17","10-29","10-22"):continue
        q("INSERT INTO daily_completions(id,user_id,daily_date,puzzle_id) VALUES(?,?,?,?)",(str(uuid.uuid4()),uid,d,pid))
        q("INSERT OR IGNORE INTO puzzle_completions(id,user_id,puzzle_id,best_rating) VALUES(?,?,?,3)",(str(uuid.uuid4()),uid,pid))
c.commit(); print("ok",q("SELECT type,count(*) FROM puzzles GROUP BY 1").fetchall())
