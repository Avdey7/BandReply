# Словари для двух раскладок (phrases_*.txt и sms.txt поднимают разговорные слова). Геометрия слов считается заранее.
import re,json,math,collections
from wordfreq import top_n_list,zipf_frequency
YS=[27,75,132,180,237,285];M=10
RU='абвгдежзийклмнопрстуфхцчшщъыьэюя';AS='abcdefghijklmnopqrstuvwxyzABCDEF'
def layout(rows,offs,kw):
    P={}
    for y,r in enumerate(rows):
        for i,c in enumerate(r):
            col=i+offs[y]; P[c]=(7+(col+.5)*kw,YS[y*2+(int(col) if offs[y]==int(offs[y]) else i)%2])
    return P
def res(p):
    d=[0]
    for a,b in zip(p,p[1:]): d.append(d[-1]+math.dist(a,b))
    o=[];j=1
    for i in range(M):
        t=d[-1]*i/(M-1)
        while j<len(p)-1 and d[j]<t: j+=1
        f=min(1,(t-d[j-1])/(d[j]-d[j-1]));a,b=p[j-1],p[j];o.append((a[0]+(b[0]-a[0])*f,a[1]+(b[1]-a[1])*f))
    return o,d[-1]
def build(words,P,T):
    g={}
    for w,f in words:
        pts=[]
        for c in w:
            if not pts or pts[-1]!=P[c]: pts.append(P[c])
        if len(pts)<2: continue
        o,L=res(pts);rec=chr(48+max(0,min(9,round((f-42)/3.7))))+chr(35+min(90,round(L/16)))
        for x,y in o[1:-1]: rec+=chr(35+min(13,int(x/15.2))+14*min(range(6),key=lambda i:abs(YS[i]-y)))
        e=g.setdefault(T[w[0]]+T[w[-1]],['',[]]);e[0]+=rec;e[1].append(''.join(T[c] for c in w[1:-1]))
    return '{'+',\n'.join(f'{k}:[{json.dumps(v[0])},"{" ".join(v[1])}"]' for k,v in sorted(g.items()))+'}'
def phrases(f):
    pairs=collections.defaultdict(collections.Counter);toks=set()
    for l in open(f):
        t=['#' if x.isdigit() else x for x in l.replace('ё','е').split()]
        for a,b in zip(['^']+t,t):
            if b!='#': pairs[a][b]+=1
        toks|={x for x in t if x!='#'}
    return ';'+''.join(k+':'+','.join(w for w,_ in c.most_common(3))+';' for k,c in sorted(pairs.items())),toks
nr,tr=phrases('phrases_ru.txt');ne,te=phrases('phrases_en.txt')
seen={}
for x in open('/home/claude/swipe/words.txt').read().split(' '):
    m=re.fullmatch(r'(\D+)(\d+)',x);w=m[1].replace('ё','е');seen[w]=max(int(m[2]),seen.get(w,0))
for w in list(tr)+open('sms.txt').read().replace('ё','е').split():
    if re.fullmatch('[а-я]+',w): seen[w]=max(56,seen.get(w,0))
rw=[x for x in sorted(seen.items(),key=lambda t:-t[1]) if len(x[0])>1][:4000]
bad=re.compile(r'fuck|shit|cunt|bitch|nigg|porn|dick|cock|puss|slut|whor|fag|rape|sex|^ass$|asshole|cum$|penis|vagin|boob|tits|nazi|damn')
en={}
for x in top_n_list('en',6000):
    w=x.replace("'",'').replace('’','')
    if re.fullmatch('[a-z]{2,}',w) and not bad.search(w): en[w]=max(en.get(w,0),round(zipf_frequency(x,'en')*10))
for w in list(te)+'okay ok yep nope thanks thx tomorrow tonight rehearsal church worship guitar drums bass keys setlist service pastor practice parking traffic groceries dinner lunch breakfast pickup gym awesome great perfect cool nice sweet honey babe congrats sorry appointment meeting office manager schedule shift lets gonna wanna gotta'.split():
    w=w.replace("'",'')
    if len(w)>1: en[w]=max(56,en.get(w,0))
ew=sorted(en.items(),key=lambda t:-t[1])[:3300]
PR=layout(['йцукенгшщзх','фывапролджэ','ячсмитьбю'],[0,0,1],198/11);PR['ъ']=PR['ь'];PE=layout(['qwertyuiop','asdfghjkl','zxcvbnm'],[0,.5,1.5],198/10)
# Для браслета словарь хранится одной строкой на язык: после gen3.py запустить node pack.mjs (пишет src/common/ru.txt и en.txt)
open('dict16.mjs','w').write('// Частоты слов: wordfreq (CC BY-SA 4.0). Запись: частота, длина пути, 8 точек пути.\nexport const ru = '+build(rw,PR,dict(zip(RU,AS)))+'\nexport const en = '+build(ew,PE,{c:c for c in 'abcdefghijklmnopqrstuvwxyz'})+'\n')
from PIL import ImageFont
import subprocess
f=ImageFont.truetype(subprocess.run("fc-match -f '%{file}' 'Noto Sans:lang=ru'",shell=True,capture_output=True,text=True).stdout,1000)
W={c:round(f.getlength(c)/10) for c in RU+'abcdefghijklmnopqrstuvwxyz'}
open('src/common/width.js','w').write('// Ширина букв в сотых долях размера шрифта: браслет не умеет измерять текст сам.\nconst W = '+json.dumps(W,ensure_ascii=False).replace('"',"'")+"""
export function widthOf(s, size) {
  let w = 0
  for (let i = 0; i < s.length; i++) {
    const c = s[i]
    const l = c.toLowerCase()
    w += ' .,|!\\''.indexOf(c) >= 0 ? 28 : c === l ? W[l] || 60 : (W[l] || 60) + 12
  }
  return Math.ceil(w * size * 0.0104)
}
""")
print(len(rw),len(ew),'слов')
json.dump({'ru':[w for w,_ in rw],'en':[w for w,_ in ew]},open('/tmp/vocab.json','w'),ensure_ascii=False)
