import json
L=[]
L+= [dict(name='01-pointing',props=dict(scenario='Pointing')),
     dict(name='02-aligned',props=dict(scenario='Aligned')),
     dict(name='03-searching-breath-peak',props=dict(scenario='Searching'),t=1.4),
     dict(name='03-searching-breath-low',props=dict(scenario='Searching'),t=0.0),
     dict(name='04-arrived',props=dict(scenario='Arrived')),
     dict(name='05-north-pole',props=dict(scenario='Live'),pole=420,t=1.4),
     dict(name='06-sheet',props=dict(scenario='Pointing'),open=True,frames=90),
     dict(name='07-sheet-typing',props=dict(scenario='Pointing'),open=True,frames=90,query='pizza')]
for i,p in enumerate([0.12,0.3,0.5,0.75]):
    L.append(dict(name='08-transform-%d-p%02d'%(i+1,int(p*100)),props=dict(scenario='Pointing'),sheet=p))
for i,f in enumerate([0,0.25,0.5,0.75,1]):
    L.append(dict(name='09-align-fill-%d'%i,props=dict(scenario='Pointing'),needle=0,set={'fill.x':f}))
for i,m in enumerate([0,0.25,0.5,0.75,1]):
    L.append(dict(name='10-arrive-morph-%d'%i,props=dict(scenario='Pointing'),needle=0,set={'morph.x':m}))
for a in range(0,360,45):
    L.append(dict(name='11-glints-%03d'%a,props=dict(scenario='Pointing'),needle=a))
print(json.dumps(dict(w=390,h=844,transparent=True,list=L)))
