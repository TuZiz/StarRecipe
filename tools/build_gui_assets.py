"""Export the reviewed pixel panels and their matching one-screen YAML resources."""
from pathlib import Path
import json
import shutil
import yaml
import re

ROOT = Path(__file__).resolve().parents[1]
OUT = ROOT/'craftengine/starrecipe-suite'
RESOURCE = ROOT/'src/main/resources'
class Quoted(yaml.SafeDumper):
    def increase_indent(self, flow=False, indentless=False):
        return super().increase_indent(flow, False)
    def represent_mapping(self, tag, mapping, flow_style=None):
        node=super().represent_mapping(tag,mapping,flow_style)
        for key,_ in node.value:
            if len(key.value)>1 and re.fullmatch(r'[a-zA-Z_][a-zA-Z0-9_.-]*',key.value): key.style=None
        return node
Quoted.add_representer(str,lambda d,s:d.represent_scalar('tag:yaml.org,2002:str',s,style="'"))
def save(path,data,comment=''):
    path.parent.mkdir(parents=True,exist_ok=True)
    path.write_text(comment+yaml.dump(data,Dumper=Quoted,allow_unicode=True,sort_keys=False,default_flow_style=False,width=160),encoding='utf-8')

# Reuse existing editable drawing functions, without running historical generators.
source=ROOT/'art/gui-suite-v2/build_preview.py'
scope={'__file__':str(ROOT/'art/gui-suite-v3/build_preview.py')}
exec(compile(source.read_text(encoding='utf-8').split('for page,(title,subtitle) in PAGES.items():')[0],str(source),'exec'),scope)
base,well=scope['base'],scope['well']
ImageDraw=scope['ImageDraw']
TYPES=[('shaped','有序配方','CRAFTING_TABLE'),('shapeless','无序配方','KNOWLEDGE_BOOK'),
       ('furnace','熔炉','FURNACE'),('blasting','高炉','BLAST_FURNACE'),('smoking','烟熏炉','SMOKER'),
       ('campfire','营火','CAMPFIRE'),('stonecutting','切石机','STONECUTTER'),
       ('smithing_transform','锻造升级','SMITHING_TABLE'),('smithing_trim','锻造纹饰','SENTRY_ARMOR_TRIM_SMITHING_TEMPLATE')]
common={
 '#':{'material':'BLACK_STAINED_GLASS_PANE','name':''},
 'S':{'action':'save','material':'LIME_DYE','name':'<#9AD1B8>保存配方','lore':['<#B8C5B7>保存后默认锁定，使用原有解锁指令或图纸解锁']},
 'B':{'action':'back','material':'ARROW','name':'<#D8BE8A>返回配方管理'},
 'O':{'action':'result','lore':['<#B8C5B7>选择背包样本后点击设置产物','<#9CAEA2>右键清空；数量取样本堆叠数量']},
 'H':{'action':'help','material':'BOOK','name':'<#D8BE8A>样本设置','lore':['<#B8C5B7>点击背包选择样本，再点击材料或产物位','<#9CAEA2>原物品不会被消耗；右键清空样本']},
 'T':{'action':'time','material':'CLOCK','name':'<#D8BE8A>烹饪时间 · <ticks> 刻','lore':['<#B8C5B7>20 刻 = 1 秒','<#9AD1B8>左键 +20 刻；右键 -20 刻']},
 'E':{'action':'experience','material':'EXPERIENCE_BOTTLE','name':'<#D8BE8A>烧炼经验 · <experience>','lore':['<#9AD1B8>左键 +0.1；右键 -0.1']},
 'P':{'action':'pattern','material':'SENTRY_ARMOR_TRIM_SMITHING_TEMPLATE','name':'<#D8BE8A>纹饰图案','lore':['<#B8C5B7><pattern>','<#9AD1B8>左键下一种；右键上一种']},
}
for i in range(1,10):common[str(i)]={'action':f'ingredient-{i}','lore':['<#B8C5B7>选择背包样本后点击设置材料','<#9CAEA2>每格消耗一个；右键清空样本']}
panels={};images={}
def skin(config,id):
    char=chr(0xEB00+len(panels))
    config['skin-id']='starrecipe:suite_'+id
    config['skin-title']=f'<shadow:#00000000><#FFFFFF><font:starrecipe:suite_space>\uea02</font><font:starrecipe:suite_gui>{char}</font><font:starrecipe:suite_space>\uea03</font></shadow><font:minecraft:default><title></font>'
    config['skin-shape']=config['shape'].copy()
    panels[id]=config
    images['starrecipe:suite_'+id]={'height':18+18*len(config['shape']),'ascent':13,'font':'starrecipe:suite_gui','file':f'starrecipe:gui/suite/{id}.png','char':char}

for name in ('main','detail','manage','editor','delete'):
    path=RESOURCE/f'gui/{name}.yml'; cfg=yaml.safe_load(path.read_text(encoding='utf-8-sig'))
    if name=='editor':
        cfg['typed-layout-version']=1;cfg['shape'][-1]='####S###B'
        cfg['title']='<#D8DCC0>新增配方 · <type>'
        cfg['items']={s:common[s] for s in ('#','1','2','3','4','5','6','7','8','9','O','H','S','B')}
    if name=='delete':
        cfg['typed-layout-version']=1;cfg['shape']=['####O####','##Y###B##','#########']
    skin(cfg,name)
    save(path,cfg,'# 木质像素背景仅覆盖容器上半区，玩家背包保持原版。\n')

cfg={'schema-version':1,'title':'<#D8DCC0>选择配方类型','shape':['#A##B##C#','#########','#D##E##F#','#########','#G##H##I#','X########'],'items':{'#':common['#'],'X':common['B']}}
for symbol,(id,title,material) in zip('ABCDEFGHI',TYPES):
    cfg['items'][symbol]={'action':'select-'+id,'material':material,'name':'<#D8BE8A>'+title,'lore':['<#9AD1B8>点击设置材料与产物']}
skin(cfg,'types');save(RESOURCE/'gui/types.yml',cfg,'# 新增配方先选择类型，再打开对应编辑页。\n')

for id,title,material in TYPES[2:]:
    smith=id.startswith('smithing')
    shape=['#########','#########','##1###O##','#########','##T###E##','####S###B']
    if smith:shape=['#########','#########','#123##O##','#########','####H####','####S###B']
    elif id=='campfire':shape[4]='##T######'
    elif id=='stonecutting':shape[4]='####H####'
    if id=='smithing_trim':shape[4]='####P####'
    symbols=set(''.join(shape)); items={s:dict(common[s]) for s in common if s in symbols}
    if smith:
        for s,label in zip('123',('模板','基底装备','添加物')):
            items[s]['lore']=['<#D8BE8A>'+label,'<#B8C5B7>选择背包样本后点击设置','<#9CAEA2>右键清空样本']
    if id=='smithing_trim':items['O']={'action':'result','lore':['<#B8C5B7>此处展示基底样本','<#9CAEA2>实际结果由装备、纹饰图案和材料决定']}
    cfg={'schema-version':1,'title':'<#D8DCC0>新增配方 · '+title,'shape':shape,'items':items}
    skin(cfg,'editor_'+id);save(RESOURCE/f'gui/editor-{id}.yml',cfg)
    shape=['#########','####W####','##a###O##','####U####','####B####']
    if smith:shape[2]='#abc##O##'
    items={'#':common['#'],'a':{'action':'ingredient-1'},'O':{'action':'result','lore':['<#B8C5B7>产物数量 · <amount>']},
      'W':{'action':'station','material':material,'name':'<#D8BE8A>'+title,'lore':['<#B8C5B7>在对应设备放入所示材料进行制作']},
      'U':{'action':'status','material':'BOOK','name':'<state>','lore':['<type>']},
      'B':{'action':'back','material':'ARROW','name':'<#D8BE8A>返回配方图鉴'}}
    if smith:items.update({'b':{'action':'ingredient-2'},'c':{'action':'ingredient-3'}})
    elif id!='stonecutting':items['W']['lore']+=['<#B8C5B7>时间 · <ticks> 刻']+([] if id=='campfire' else ['<#B8C5B7>经验 · <experience>'])
    cfg={'schema-version':1,'title':'<#D8DCC0>配方详情 · '+title,'shape':shape,'items':items}
    skin(cfg,'detail_'+id);save(RESOURCE/f'gui/detail-{id}.yml',cfg)

texture_dir=OUT/'resourcepack/assets/starrecipe/textures/gui/suite';texture_dir.mkdir(parents=True,exist_ok=True)
for id,cfg in panels.items():
    im=base(len(cfg['shape']));d=ImageDraw.Draw(im)
    for r,row in enumerate(cfg['shape']):
        for c,ch in enumerate(row):
            action=cfg['items'].get(ch,{}).get('action','decoration')
            if action=='decoration':continue
            well(d,8+c*18,18+r*18,'#C47E68' if action=='delete' else '#80B19C' if action in ('result','save','fill','add') else '#A17A48')
    if id in ('editor','detail'):
        ay=62 if id=='editor' else 44;ax=85
    elif id.startswith(('editor_','detail_')):ay=62;ax=94 if 'smithing' in id else 80
    else:ay=None
    if ay:
        d.rectangle((ax,ay-1,ax+9,ay+1),fill='#D8B67B');d.polygon([(ax+9,ay-5),(ax+15,ay),(ax+9,ay+5)],fill='#D8B67B')
    im.save(texture_dir/f'{id}.png')
save(OUT/'configuration/images.yml',{'schema-version':1,'images':images},'# 仅覆盖上半区；与对应 gui/*.yml 的 skin-shape 严格一致。\n')
save(OUT/'pack.yml',{'schema-version':1,'name':'StarRecipe 木质菜单','author':'StarRecipe','version':'1.4.0','namespace':'starrecipe'})
fontdir=OUT/'resourcepack/assets/starrecipe/font';fontdir.mkdir(parents=True,exist_ok=True)
(fontdir/'suite_space.json').write_text(json.dumps({'providers':[{'type':'space','advances':{'\uea02':-8,'\uea03':-169}}]},ensure_ascii=False),encoding='utf-8')
lang={'schema-version':1,**{id:'<#D8BE8A>'+title for id,title,_ in TYPES[2:]},
 'editor-duplicate-device':'<#DD8F79>✖ <#D8DCC0>已有相同材料的设备配方。<#9CAEA2>请先删除原配方，避免设备选中错误的产物。',
 'editor-device-invalid':'<#DD8F79>✖ <#D8DCC0>配方样本尚未设置完整。<#9CAEA2>请补齐材料与产物；锻造产物限 1 个，纹饰基底必须为盔甲。',
 'device-required':'<#D8BE8A>▪ <#D8DCC0>此配方需要对应设备。<#9CAEA2>请按详情中的设备与材料制作。',
 'device-denied':'<#DD8F79>✖ <#D8DCC0>暂时无法制作。<#9CAEA2>请确认配方已解锁、材料正确且拥有使用权限。'}
save(RESOURCE/'lang/types.yml',lang,'# 新增设备类型与玩家反馈。\n')
print(f'Exported {len(panels)} upper-only textures and matching GUI resources.')
