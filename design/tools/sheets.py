import sys
from PIL import Image, ImageDraw, ImageFont
# Usage: python3 sheets.py <framesDir> <outDir>   (frames from: node render.js ../prototype/Main.dc.html "$(python3 jobs.py)" <framesDir>)
D=sys.argv[1].rstrip('/')+'/'; O=sys.argv[2]
def font(size, wght=400):
    f=ImageFont.truetype(__import__('os').path.join(__import__('os').path.dirname(__file__),'..','fonts','Heming-Variable.ttf'), size)
    try: f.set_variation_by_axes([wght])
    except Exception: pass
    return f
BG=(22,4,6); INK=(232,227,216); MUT=(163,149,140)
def board(title, items, cols, cell, crop=None, scale=1.0, sub=None):
    cw,ch=int(cell[0]*scale),int(cell[1]*scale)
    rows=(len(items)+cols-1)//cols; pad=48; cap=70
    W=pad*2+cols*cw+(cols-1)*32; Ht=150+rows*(ch+cap)+(rows-1)*24+pad
    im=Image.new('RGB',(W,Ht),BG); d=ImageDraw.Draw(im)
    d.text((pad,44),title,font=font(44,300),fill=INK)
    if sub: d.text((pad,104),sub,font=font(18),fill=MUT)
    for i,(name,label) in enumerate(items):
        r,c=divmod(i,cols); x=pad+c*(cw+32); y=150+r*(ch+cap+24)
        s=Image.open(D+name+'.png').convert('RGBA')
        if crop: s=s.crop(crop)
        s=s.resize((cw,ch),Image.LANCZOS)
        im.paste(s,(x,y),s)
        d.text((x,y+ch+16),label,font=font(20,500),fill=INK)
    im.save(O+'/'+title.split(' —')[0].lower().replace(' ','-')+'.png')
P=(390*2,844*2)
board('States — main screen',[('01-pointing','Pointing'),('02-aligned','Aligned (within 7 deg)'),('03-searching-breath-peak','Searching'),('04-arrived','Arrived (within 20 m)'),('05-north-pole','North Pole, aligned')],5,P,scale=0.25*2*0.9*1.0/0.9*0.9)
board('Sheet — choose a target',[('01-pointing','Closed'),('06-sheet','Open'),('07-sheet-typing','Typing')],3,P,scale=0.45)
board('Transform — chevron grows into the sheet',[('01-pointing','p = 0'),('08-transform-1-p12','p = 0.12'),('08-transform-2-p30','p = 0.30'),('08-transform-3-p50','p = 0.50'),('08-transform-4-p75','p = 0.75'),('06-sheet','p = 1')],6,P,scale=0.3)
DIAL=(30,380,750,1100)
board('Alignment — gold fills in',[('09-align-fill-%d'%i,'fill %.2f'%f) for i,f in enumerate([0,.25,.5,.75,1])],5,(720,720),crop=DIAL,scale=0.42)
board('Arrival — arrowhead melts into a bead',[('10-arrive-morph-%d'%i,'morph %.2f'%f) for i,f in enumerate([0,.25,.5,.75,1])],5,(720,720),crop=DIAL,scale=0.42)
board('Glints — speculars move with the angle',[('11-glints-%03d'%a,'%d deg'%a) for a in range(0,360,45)],4,(720,720),crop=DIAL,scale=0.5,sub='Light is fixed at the top left. Edges facing it catch a bright glint; edges facing away catch a faint one.')
board('Searching — the groove breathes',[('03-searching-breath-low','Breath low'),('03-searching-breath-peak','Breath peak')],2,(720,720),crop=DIAL,scale=0.6)
