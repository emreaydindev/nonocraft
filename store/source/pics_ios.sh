# pics2.sh <ip|pad> <lang> : store pictures into out_ios, plus a sheet
cd "$SHOTS_DIR"  # needs the built render.swift next to the pages
[ $1 = ip ] && { C=1080x2347; W=1206; H=2622; F=iphone; SW=2240; SH=620; IH=600; } || { C=1080x1440; W=2064; H=2752; F=ipad; SW=2760; SH=1040; IH=510; }
O=$PWD/out_ios/$2/$F; mkdir -p $O; A=(); i=1
for s in 1 2 3 4 5 6 8; do A+=($PWD/$1_s${s}_$2.html $O/$i.png $C); i=$((i+1)); done
SCALE=$(python3 -c "print($W/1080)") ./render $PWD/ "${A[@]}" | grep -v ^ok
for f in $O/*.png; do [ "$(sips -g pixelHeight $f | awk 'END{print $2}')" = $H ] || sips -z $H $W $f >/dev/null; done
sips -g pixelWidth -g pixelHeight $O/*.png | grep pixel | sort | uniq -c
h=""; for i in 1 2 3 4 5 6 7; do h+="<img src=out_ios/$2/$F/$i.png height=$IH style='margin:4px'>"; done
echo "<body style='margin:0;font-size:0;background:#777;width:${SW}px'>$h" > sh_$1_$2.html
SCALE=1 ./render $PWD/ $PWD/sh_$1_$2.html $PWD/sh_$1_$2.png ${SW}x$SH; sips -Z 2000 sh_$1_$2.png >/dev/null
