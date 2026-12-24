# Play Store page

Copy each block into Play Console › Grow › Store presence › Main store listing. Limits: name 30, short 80, long 4000 characters. Images: `play/en`, `play/tr`, `play/icon-512.png`.

## English

**Name**

```
Nonocraft: Nonogram Puzzles
```

**Short description**

```
1,500 hand-drawn nonograms, a new puzzle every day, and a studio for your own.
```

**Full description**

```
Every nonogram hides a picture. Read the numbers, fill the squares, and find out what it is.

1,500 HAND-DRAWN LEVELS
One hundred chapters, from tiny first drawings to big boards. Each picture was drawn by hand, and every puzzle can be solved by logic alone. You never have to guess.

A NEW PUZZLE EVERY DAY
Come back daily, keep your streak, and watch the calendar fill with the pictures you solved.

DRAW YOUR OWN
The design studio turns your drawing into a real puzzle and tells you right away whether it can be solved. Paint in one colour or many, use the mirror, or start from a photo or a few words.

SOLVE WHAT OTHERS DREW
Browse puzzles from other players, like and comment on them, follow the people you enjoy, and build your own playlists.

EASY TO PLAY
• Slide over many squares at once, or use the stick
• Pinch to zoom on big boards
• Finished rows cross out their empty squares by themselves
• Hints when you are stuck
• Hardcore mode: one mistake and it's over

MADE FOR YOU
• Random puzzles work offline
• Dark and light looks
• Shapes for colour-blind players, large text and screen reader support
• English and Turkish

New to nonograms? A short tutorial shows you everything in a minute.
```

## Türkçe

**Ad**

```
Nonocraft: Nonogram Bulmaca
```

**Kısa açıklama**

```
Elle çizilmiş 1.500 nonogram, her gün yeni bulmaca ve kendi çizimlerin.
```

**Uzun açıklama**

```
Her nonogram bir resim saklar. Sayıları oku, kareleri doldur ve ne olduğunu bul.

ELLE ÇİZİLMİŞ 1.500 BÖLÜM
Küçük ilk çizimlerden büyük tahtalara yüz bölüm başlığı. Her resim elle çizildi ve her bulmaca yalnızca mantıkla çözülür. Tahmin etmen gerekmez.

HER GÜN YENİ BİR BULMACA
Her gün uğra, serini sürdür ve takvimin çözdüğün resimlerle dolmasını izle.

KENDİN ÇİZ
Tasarım stüdyosu çizimini gerçek bir bulmacaya çevirir ve çözülüp çözülemeyeceğini hemen söyler. Tek renkle ya da çok renkle boya, aynayı kullan, bir fotoğraftan ya da birkaç kelimeden başla.

BAŞKALARININ ÇİZDİKLERİNİ ÇÖZ
Diğer oyuncuların bulmacalarına göz at, beğen, yorum yap, sevdiğin kişileri takip et ve kendi listelerini oluştur.

OYNAMASI KOLAY
• Parmağını kaydırarak birçok kareyi birden doldur ya da kolu kullan
• Büyük tahtalarda iki parmakla yakınlaş
• Biten satırlar boş karelerini kendisi işaretler
• Takıldığında ipucu
• Hardcore modu: tek hata ve oyun biter

SANA GÖRE
• Rastgele bulmacalar internetsiz de oynanır
• Koyu ve açık görünüm
• Renk körlüğü için şekiller, büyük yazı ve ekran okuyucu desteği
• Türkçe ve İngilizce

Nonogram nedir bilmiyor musun? Kısa anlatım bir dakikada her şeyi gösterir.
```

**What's new (first release)** `<en-US>` / `<tr-TR>`

```
<en-US>
Gridverse is now Nonocraft: a completely new game with 1,500 hand-drawn levels, a daily puzzle, a drawing studio and a community.
</en-US>
<tr-TR>
Gridverse artık Nonocraft: elle çizilmiş 1.500 bölüm, günlük bulmaca, çizim stüdyosu ve toplulukla yepyeni bir oyun.
</tr-TR>
```

---

# Data safety answers

App content › Data safety. Written from what the app does on 2026-12-24, usage statistics (Firebase Analytics) included, plus Crashlytics, which is planned. **If Crashlytics is not in the release, leave out the line marked (planned).** Compare with the Google Mobile Ads, Firebase and RevenueCat disclosure pages when you fill it in, because SDKs change.

**First questions**
- Collects or shares user data: **yes**
- Encrypted in transit: **yes**
- Ways to create an account: username and password, OAuth
- Delete account link: `https://nonocraft.emreaydin.dev/delete-account`

"Shared" below means given to AdMob for ads. Our hosting, email, purchase and notification providers work for us, which Google doesn't count as sharing.

| Data | Collected | Shared | Optional? | Why |
|---|---|---|---|---|
| Name (only from Google sign-in, to suggest a username) | yes | no | optional | Account management |
| Email address | yes | no | optional | Account management, app functionality |
| User IDs | yes | no | required | App functionality, account management |
| Approximate location (AdMob, from the IP address) | yes | yes | required | Advertising |
| Purchase history | yes | no | optional | App functionality |
| Photos (made into a puzzle and thrown away at once: tick "processed ephemerally") | yes | no | optional | App functionality |
| App interactions (the usage statistics can be turned off, the game results and ads can't) | yes | yes | required | App functionality, advertising, analytics |
| Other user-generated content (puzzles, comments, lists, bio) | yes | no | optional | App functionality |
| Crash logs (planned; same switch as the usage statistics) | yes | no | optional | Analytics |
| Diagnostics (AdMob) | yes | yes | required | Advertising, analytics |
| Device or other IDs (advertising ID, push token, Firebase's random installation ID) | yes | yes | required | Advertising, app functionality, analytics |

Not collected: phone number, address, card details, precise location, contacts, calendar, messages, files, audio, health, web history.

# Other forms

- Ads: **yes**. Advertising ID: **yes**, for advertising only. Our usage statistics don't use it
- Target age: 13–15, 16–17, 18 and over. Nothing below 13
- Content rating: a game with user-made content and chat-like comments that can be reported and blocked, and digital purchases. No violence, gambling, sex or drugs
- News, health, finance, government app: no
- App access: "some parts are restricted". Give the demo account
