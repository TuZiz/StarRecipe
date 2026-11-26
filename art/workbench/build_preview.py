"""Original pixel-drawn candidate, not AI-generated artwork or a game screenshot."""
from pathlib import Path
import json
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parents[2]
ART = ROOT / 'art' / 'workbench'
PACK = ROOT / 'craftengine' / 'starrecipe-workbench'
TEX = PACK / 'resourcepack/assets/starrecipe/textures/gui'
TEX.mkdir(parents=True, exist_ok=True)
(PACK / 'configuration').mkdir(parents=True, exist_ok=True)
(PACK / 'resourcepack/assets/starrecipe/font').mkdir(parents=True, exist_ok=True)

def rect(d, box, color):
    d.rectangle(box, fill=color)

def slot(d, x, y, accent=False):
    rect(d, (x-1,y-1,x+16,y+16), '#291E19')
    rect(d, (x,y,x+15,y+15), '#49392D')
    d.line((x,y,x+15,y), fill='#201A17')
    d.line((x,y,x,y+15), fill='#201A17')
    d.line((x-1,y+16,x+16,y+16), fill='#A07A4C' if not accent else '#659C8A')
    d.point((x+15,y+15), fill='#77583A')

def background(rows, detail):
    h = 114 + 18*rows
    im = Image.new('RGBA', (176,h), '#251C18')
    d = ImageDraw.Draw(im)
    rect(d,(1,1,174,h-2),'#A17B4B')
    rect(d,(2,2,173,h-3),'#704D32')
    rect(d,(4,4,171,h-5),'#543D2B')
    for y in range(17,h-6,12):
        rect(d,(5,y,170,y+9),'#654932' if y%24 else '#60442F')
        d.line((5,y+10,170,y+10), fill='#402E23')
        for x in range(10,150,31):
            d.line((x,y+3,x+12,y+3),fill='#6F5035')
            d.line((x+5,y+7,x+19,y+7),fill='#59402D')
    # Recessed dark nameplate and restrained teal inlay.
    rect(d,(7,4,168,15),'#302820')
    d.line((8,15,167,15),fill='#B58D57')
    for x in (3,170):
        for y in (3,h-7):
            rect(d,(x,y,x+2,y+3),'#C49857')
            d.point((x+1,y+1),fill='#4A3627')
    d.line((7,19,16,19),fill='#77A28C')
    d.line((159,19,168,19),fill='#77A28C')
    if detail:
        rect(d,(22,31,82,89),'#3B2B23')
        for row in range(3):
            for col in range(3): slot(d,26+18*col,36+18*row)
        slot(d,98,36,True)
        slot(d,98,72)
        # Small rightward crafting arrow at the actual output's row.
        d.line((84,43,93,43),fill='#D0A867',width=2)
        d.line((90,40,93,43),fill='#D0A867')
        d.line((90,46,93,43),fill='#D0A867')
        slot(d,80,90,True)
        # Quiet workbench corner medallion.
        rect(d,(137,40,154,57),'#3D2C22')
        for i in range(3):
            for j in range(3): rect(d,(139+i*5,42+j*5,142+i*5,45+j*5),'#9E7648')
    else:
        rect(d,(22,31,153,106),'#3B2B23')
        for row in range(1,5):
            for col in range(1,8): slot(d,8+18*col,18+18*row)
        for col in (2,3,4,5): slot(d,8+18*col,108,True)
    top = 18*rows+18
    d.line((5,top-1,170,top-1),fill='#2D211B')
    d.line((5,top,170,top),fill='#B08B56')
    # Player inventory: vanilla item positions, including 4px hotbar separation.
    invy = rows*18+32
    for row in range(3):
        for col in range(9): slot(d,8+col*18,invy+row*18)
    for col in range(9): slot(d,8+col*18,invy+58)
    # Tiny backpack glyph; no baked functional titles or item/amount artwork.
    by=invy-12
    rect(d,(8,by+2,14,by+8),'#B79662')
    rect(d,(9,by,13,by+1),'#B79662')
    rect(d,(10,by+4,12,by+5),'#63472F')
    return im

panels = [('list',6,False),('detail',5,True)]
for name,rows,detail in panels:
    im=background(rows,detail)
    im.save(TEX/f'{name}-v1.png')
    im.resize((im.width*4,im.height*4),Image.Resampling.NEAREST).save(ART/f'{name}-texture-preview.png')

(PACK/'pack.yml').write_text("schema-version: 1\nname: 'StarRecipe 工作台像素皮肤 · 预览1'\nauthor: 'StarRecipe'\nversion: '1.0.0-preview'\nnamespace: 'starrecipe'\n",encoding='utf-8')
(PACK/'configuration/images.yml').write_text("""schema-version: 1
# 与默认胸箱坐标一致：列表6行、详情5行，包含玩家背包。
# 原点从标题(8,6)前移8px；字体ascent13。
images:
  starrecipe:workbench_list:
    height: 222
    ascent: 13
    font: 'starrecipe:gui'
    file: 'starrecipe:gui/list-v1.png'
    char: ''
  starrecipe:workbench_detail:
    height: 204
    ascent: 13
    font: 'starrecipe:gui'
    file: 'starrecipe:gui/detail-v1.png'
    char: ''
""",encoding='utf-8')
(PACK/'resourcepack/assets/starrecipe/font/space.json').write_text(json.dumps({'providers':[{'type':'space','advances':{'\uea02':-8,'\uea03':-169}}]},ensure_ascii=False),encoding='utf-8')

# Build a clearly labelled layout preview, native-title labels and sample icon placement.
font=ImageFont.truetype('C:/Windows/Fonts/msyh.ttc',22)
small=ImageFont.truetype('C:/Windows/Fonts/msyh.ttc',17)
titlefont=ImageFont.truetype('C:/Windows/Fonts/msyhbd.ttc',27)
canvas=Image.new('RGB',(1560,1120),'#171C1E')
out=ImageDraw.Draw(canvas)
out.text((50,24),'工作台 · 配方菜单覆盖预览',font=titlefont,fill='#E5D6B7')
out.text((50,66),'像素绘制稿 / 布局合成预览，非游戏截图    ·    胡桃木边框 / 暖木面 / 青绿操作区',font=small,fill='#A7B8B2')
for x,(name,rows,detail) in zip((50,806),panels):
    im=background(rows,detail).resize((704,(114+18*rows)*4),Image.Resampling.NEAREST)
    canvas.paste(im,(x,140),im)
    out.text((x,106),'配方详情 · 3×3材料 / 产物 / 状态 / 返回' if detail else '配方图鉴 · 28个配方位 / 分类 / 翻页',font=small,fill='#B6CEBF')
    out.text((x+32,140+20),'配方详情' if detail else '配方图鉴',font=font,fill='#C5E0C8')
    out.text((x+68,140+(18*rows+20)*4),'背包',font=small,fill='#D2B88D')
out.text((50,1062),'物品图标、数量与悬停提示由游戏实时显示；画面仅展示背景和实际槽位。',font=small,fill='#A7B8B2')
canvas.save(ART/'workbench-preview-v1.png')
print('Created 2 RGBA backgrounds, CE pack and combined preview')
