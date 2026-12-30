import fs from 'fs';import os from 'os';import path from 'path';import{pathToFileURL}from'url'
const t=fs.mkdtempSync(path.join(os.tmpdir(),'kb-')),r=f=>fs.readFileSync('src/'+f,'utf8'),I=f=>import(pathToFileURL(t+'/'+f))
for(const f of['decoder','width'])fs.writeFileSync(`${t}/${f}.mjs`,r(`common/${f}.js`))
const src=r('pages/kb/kb.ux')
fs.writeFileSync(t+'/kb.mjs',src.match(/<script>([\s\S]*?)<\/script>/)[1].replace(/import app.*/,'const app={terminate(){globalThis.back=(globalThis.back||0)+1}}').replace(/import vibrator.*/,'const vibrator={vibrate(){}}').replace(/import storage.*/,'const storage={set(o){(globalThis.S=globalThis.S||{})[o.key]=o.value;if(o.complete)o.complete()},get(o){o.success((globalThis.S||{})[o.key]||"")}}').replace(/import file.*/,'const file={readText(o){globalThis.F=()=>o.success({text:globalThis.TXT(o.uri)});if(!globalThis.SLOW)globalThis.F()}}').replace('../../common/decoder.js','./decoder.mjs').replace('../../common/width.js','./width.mjs').replace(/import \* as link.*/,'const link=globalThis.L'))
globalThis.TXT=u=>fs.readFileSync('src'+u,'utf8')
const L=globalThis.L={out:[],open(f){L.on=f},hello(){L.out.push('hi')},heard(){},reply(id,n,text,at){L.out.push({id,n,text,at})},drop(id){(L.dropped=L.dropped||[]).push(id)},answered(){L.done=(L.done||0)+1},close(){}}
const D=await I('decoder.mjs'),P=(await I('kb.mjs')).default
const list=()=>{const p=Object.assign({},JSON.parse(JSON.stringify(P.private)),P);p.onInit();return p},open=()=>{const p=list();p.write(null);let c;p.back=()=>{if(!c){c=1;p.saveDraft();globalThis.back=(globalThis.back||0)+1}};return p}
const ev=(x,y)=>({touches:[{clientX:x,clientY:y}]}),ok=(a,b)=>{if(a!==b)throw Error(`ждали ${b}, вышло ${a}`)}
let pg=open();const TOP=84,K={ru:{},en:{}};for(const l in K)D.layout(l).keys.forEach(k=>K[l][k.c]=k)
const sw=w=>{const q=[...w].map(c=>K[pg.lang][c]);pg.onStart(ev(q[0].x,TOP+q[0].y));for(let i=1;i<q.length;i++)for(let j=1;j<=6;j++)pg.onMove(ev(q[i-1].x+(q[i].x-q[i-1].x)*j/6,TOP+q[i-1].y+(q[i].y-q[i-1].y)*j/6));pg.onEnd({})}
const idx=y=>{const st=pg.view==='list'?122:88,o=y-72,i=Math.floor(o/st);return y<72||y>=438||o-i*st>=st-8||i>=(pg.view==='list'?pg.cards:pg.rows).length?-1:i}
const end=(x,y)=>({touches:[],changedTouches:[{clientX:x,clientY:y}]}),dn=(x,y)=>pg.view==='kb'?pg.onStart(ev(x,y)):pg.overStart(ev(x,y)),up=(x,y,kb=pg.view==='kb')=>kb?pg.onEnd({}):pg.overEnd(end(x,y))
const tap=(x,y)=>{pg.acted=0;const v=pg.view,i=v==='list'||v==='set'?idx(y):-1;if(v==='list'&&i>=0)pg.cardDown(i);dn(x,y);up(x,y);if(v==='list'&&i>=0)pg.cardTap(i);if(v==='set'&&i>=0)pg.rowTap(i);if(v==='read'&&y>=72&&y<438)pg.textTap()}
const mv=(x,y,X,Y)=>{pg.acted=0;if(pg.view==='list'){const i=idx(y);if(i>=0)pg.cardDown(i)}const kb=pg.view==='kb';dn(x,y);if(kb){pg.onMove(ev((x+X)/2,(y+Y)/2));pg.onMove(ev(X,Y))}up(X,Y,kb)},key=c=>tap(K[pg.lang][c].x,TOP+K[pg.lang][c].y)
const B={lang:[32,428],mode:[81,428],mark:[130,428],del:[180,428],send:[106,478]},b=n=>n==='word'?mv(170,430,70,430):tap(...B[n])
// первое слово быстрее словаря: дождётся и встанет на место, а без словаря буквы касанием всё равно пишутся
globalThis.SLOW=1;sw('привет');ok(pg.words.length,0);key('я');ok(pg.words.join(),'я');b('del');F();ok(pg.words.join(),'привет');b('word');SLOW=0;pg.prepare()
{const keep=globalThis.TXT;globalThis.TXT=()=>'';pg.press('lang');sw('hello');ok(pg.name,'No dictionary');ok(pg.words.length,0);globalThis.TXT=keep;pg.lastKb=0;sw('hello');ok(pg.words.join(),'hello');b('word');pg.press('lang');pg.name=''}
// ввод, цифры, знаки
sw('буду');sw('через');b('mode');tap(35,TOP+40);tap(106,TOP+276);b('mode');sw('минут');ok(pg.shown,'Буду через 10 минут|')
ok(pg.markText,'.');b('mark');ok(pg.shown,'Буду через 10 минут.|');b('mark');ok(pg.shown,'Буду через 10 минут,|');b('mark');b('mark');b('mark');ok(pg.shown,'Буду через 10 минут|')
b('mark');sw('как');ok(pg.markText,'?');sw('дела');b('mark');ok(pg.shown,'Буду через 10 минут. Как дела?|')
// свайп влево стирает, вправо закрывает, на буквах ни то ни другое
mv(170,430,70,430);ok(pg.shown,'Буду через 10 минут. Как|');mv(30,250,190,250);ok(globalThis.back,undefined);b('word');ok(pg.onBackPress(),true)
// касание по тексту перебирает варианты и возвращается к первому
const w0=(sw('дела'),pg.words.at(-1)),n=pg.alts.length;tap(100,60);if(n>1&&pg.words.at(-1)===w0)throw Error('вариант не сменился');for(let i=1;i<n;i++)tap(100,60);ok(pg.words.at(-1),w0)
// прокрутка строки
const e0=pg.runX;ok(pg.moreL,'‹');pg.onStart(ev(60,60));pg.drag.at-=400;pg.onMove(ev(120,60));ok(pg.runX,e0+60);pg.onMove(ev(2000,60));ok(pg.runX,0);ok(pg.moreL,'');ok(pg.moreR,'›');pg.onEnd({});ok(globalThis.back,undefined)
// черновик и выход
const full=pg.words.join(' ');for(const w of[[40,60,130,62],[30,60,200,60],[10,50,190,70]])mv(...w);ok(globalThis.back,undefined);mv(40,430,130,432);ok(globalThis.back,1);pg.lastKb=0;pg.onSwipe({direction:'right'});pg.onBackPress();ok(globalThis.back,1)
pg=open();ok(pg.words.join(' '),full);b('send');pg=open();ok(pg.words.length,0)
for(const [x,y,X,Y] of [[40,430,120,435],[50,478,140,470],[60,14,150,16]]){globalThis.back=0;mv(x,y,X,Y);ok(globalThis.back,1);pg=open()}
// от левого края по буквам, строка текста не закрывает никогда; обычные слова не закрывают
for(const l of['ru','en'])for(const y of[110,200,300,380]){pg=open();if(pg.lang!==l)pg.press('lang');globalThis.back=0;mv(6,y,170,y+12);ok(globalThis.back,l==='en'&&y===200?0:1)}
pg=open();if(pg.lang!=='ru')pg.press('lang');for(const w of['почему','смогу','писать','точно'])sw(w);globalThis.back=0;mv(50,60,150,64);ok(globalThis.back,0);mv(40,430,150,434);ok(globalThis.back,1);const keep=JSON.parse(S.draft);ok(keep.words.length,4)
const V0=JSON.parse(fs.readFileSync('/tmp/vocab.json','utf8'));for(const l of['ru','en']){pg=open();if(pg.lang!==l)pg.press('lang');globalThis.back=0;for(const w of V0[l])if(!/ъ/.test(w)&&new Set(w).size>1){pg.words=[];sw(w);if(globalThis.back)throw Error('закрылось на слове '+w)}}
S.draft='';pg=open();if(pg.lang!=='ru')pg.press('lang')
// новое слово: один раз по буквам, дальше свайпом, в том числе после перезапуска
sw('бакстер');if(pg.words[0]==='бакстер')throw Error('слово уже было');b('word');for(const c of'бакстер')key(c);ok(pg.words[0],'бакстер');b('send');sw('бакстер');ok(pg.words[0],'бакстер');b('word');pg=open();sw('бакстер');ok(pg.shown,'Бакстер|');b('word')
// зажатие: сначала буквы, потом слова, отпустил и остановилось, касание по тексту возвращает
const wait=ms=>new Promise(f=>setTimeout(f,ms));for(const w of['привет','как','дела'])sw(w)
// одно касание: одна буква, потом слово можно дописать касаниями
b('del');ok(pg.shown,'Привет как дел|');b('del');key('н');key('ь');ok(pg.shown,'Привет как день|');for(let i=0;i<4;i++)b('del');ok(pg.shown,'Привет как|');sw('дела');b('mark');b('del');ok(pg.shown,'Привет как дела|')
b('word');for(const w of['сегодня','вечером','дома'])sw(w);const was=pg.words.join(' ');
pg.onStart(ev(...B.del));await wait(300);ok(pg.words.join(' '),was);await wait(330);const mid=pg.words.join(' ');if(!(was.startsWith(mid)&&was.length-mid.length>=2&&was.length-mid.length<=4))throw Error('темп букв: '+mid);pg.onMove(ev(150,440));pg.onEnd({});await wait(400);ok(pg.words.join(' '),mid)
tap(100,60);ok(pg.words.join(' '),was)
pg.onStart(ev(...B.del));await wait(400+90*12+100);const n1=pg.words.length;await wait(300);ok(pg.words.length,n1-1);await wait(900);ok(pg.words.length,0);pg.onEnd({});tap(100,60);ok(pg.words.join(' '),was)
pg.onStart(ev(...B.del));pg.onLong();ok(pg.steps,1);await wait(100);pg.onCancel();const st=pg.words.join(' ');await wait(300);ok(pg.words.join(' '),st);sw('да');const af=pg.words.join(' ');tap(100,60);if(pg.words.length!==af.split(' ').length)throw Error('вернул после ввода')
pg.onStart(ev(...B.del));pg.onMove(ev(100,428));await wait(600);ok(pg.steps,0);pg.onEnd({});pg.words=[];pg.alts=[];pg.draw()
// английский
b('lang');ok(pg.langText,'ру');for(const w of['im','on','my','way'])sw(w);ok(pg.shown,"I'm on my way|");b('mark');key('i');sw('will');sw('call');sw('you');ok(pg.shown,"I'm on my way. I will call you|");b('send');pg=open();ok(pg.lang,'en');b('lang')
if(Object.keys(pg.own.ru).length>80)throw Error('много слов')
// ---- ответ на сообщение ----
{
const it=(id,who,text)=>({id,who,text,at:1}),long='Привет! '.repeat(30).trim(),six=[it('a','Мама','Ты где?'),it('b','Иван Петров',long),it('c','C','3'),it('d','D','4'),it('e','E','5')]
S.draft='';S.lang='"ru"';globalThis.back=0;pg=list();ok(pg.view,'list');L.on({t:'list',on:true,items:six});ok(pg.cards.length,5);ok(pg.head,'Chats')
// список прокручивается до конца и не дальше; прокрутка ничего не открывает
mv(100,400,100,100);ok(pg.view,'list');ok(pg.cards.length,5)
// промежуток между карточками ничего не открывает
tap(100,192);ok(pg.view,'list')
// вкладка опций: каждый переключатель работает сразу и переживает перезапуск
tap(150,480);ok(pg.view,'set');ok(pg.head,'Settings');ok(pg.cards.length,0);ok(pg.rows.length,6);ok(pg.rows[3].note,'Connected')
let buzz=0;const vb=pg.buzz;pg.buzz=function(m){if(this.opt.vibro)buzz++};tap(100,100);ok(pg.opt.vibro,false);ok(pg.rows[0].note,'Off');ok(buzz,0);tap(100,100);ok(pg.opt.vibro,true);ok(buzz,1);pg.buzz=vb
const yel=z=>{z.showKeys();return z.keys.some(k=>k.k==='#ffc94d')};ok(yel(pg),true);tap(100,190);ok(yel(pg),false);{const z=list();ok(z.opt.vowel,false);z.write(null);ok(z.keys.some(k=>k.k==='#ffc94d'),false)}tap(100,190);ok(pg.opt.vowel,true)
mv(100,400,100,200);ok(pg.view,'set');pg.rowTap(4);ok(pg.view,'kb');ok(pg.to,null);ok(pg.sendText,'Done');mv(40,430,150,435);ok(pg.view,'set')
mv(20,200,150,205);ok(pg.view,'list');ok(back,0);tap(150,480);tap(50,480);ok(pg.view,'list')
{pg=list();L.on({t:'list',on:true,items:six})}
// длинный текст листается и не уходит за края; касание открывает ответ, назад к списку, потом наружу
tap(100,250);ok(pg.view,'read');ok(pg.head,'Иван Петров');mv(100,400,100,150);ok(pg.view,'read');if(pg.fullH<366)throw Error('высота текста '+pg.fullH)
mv(20,200,150,205);ok(pg.view,'list');ok(back,0);tap(100,100);ok(pg.head,'Мама');tap(100,200);ok(pg.view,'kb');ok(pg.name,'Мама');ok(pg.sendText,'Send')
b('send');ok(L.out.length,0) // пустое не отправляется
sw('буду');sw('дома');const mum=pg.text();b('send');let o=L.out.at(-1);ok(o.id,'a');ok(o.text,'Буду дома');ok(pg.name,'Sending…')
// пока ответ в пути, ничего не меняется и второй раз не уходит
sw('да');b('del');b('send');ok(L.out.length,1);ok(pg.text(),mum)
L.on({t:'late',n:o.n});ok(pg.name,'No answer');b('send');ok(L.out.length,2);ok(L.out[1].n,o.n) // повтор под тем же номером
L.on({t:'ok',n:'чужой'});ok(pg.finished,false)
L.on({t:'no',n:o.n,why:'old'});ok(pg.name,'Chat closed');ok(pg.nameK,'#ff9d80');sw('да');ok(pg.name,'Мама');b('send');if(L.out[2].n===o.n)throw Error('номер тот же')
L.on({t:'ok',n:L.out[2].n});ok(pg.view,'done');ok(pg.full,'Мама');ok(L.out.length,3);await wait(1500);ok(pg.view,'list');ok(JSON.parse(S.draft),'')
// отвеченное ушло из списка и не возвращается, а новое сообщение того же человека видно
ok(pg.cards.length,4);ok(pg.cards[0].who,'Иван Петров');ok(L.out[2].at,1);L.on({t:'list',on:true,items:six});ok(pg.cards.length,4);L.on({t:'new',item:{...it('a','Мама','Ок'),at:2}});ok(pg.cards[0].text,'Ок')
const again=()=>{pg.cleared={};L.on({t:'list',on:true,items:six});ok(pg.cards.length,5)};again()
// свайп влево убирает карточку и говорит телефону; дважды сообщённый взмах убирает одну; вправо и вверх ничего не убирают
L.dropped=[];mv(150,250,60,255);ok(pg.out,'b');pg.onSwipe({direction:'left'});ok(pg.view,'list');await wait(260);ok(pg.cards.length,4);ok(pg.cards.some(c=>c.id==='b'),false);ok(L.dropped.join(),'b')
L.on({t:'list',on:true,items:six});ok(pg.cards.length,4);ok(L.dropped.join(),'b,b') // телефон не услышал: напомнили
mv(100,250,100,120);ok(pg.cards.length,4);pg.acted=0;pg.cardDown(0);pg.onSwipe({direction:'left'});await wait(260);ok(pg.cards.length,3);pg.acted=0;pg.down=null;pg.onSwipe({direction:'left'});await wait(260);ok(pg.cards.length,3)
pg.cardDown(0);pg.onSwipe({direction:'right'});ok(pg.onBackPress(),false);ok(back,0);await wait(700);ok(back,1);back=0;S.exit='';ok(pg.cards.length,3) // вправо выходит и ничего не убирает
pg=list();again()
// черновик виден только своему собеседнику, в том числе после перезапуска
tap(100,100);tap(100,200);ok(pg.words.length,0);sw('привет');mv(170,478,40,478);ok(pg.words.length,0);sw('привет');mv(40,430,150,435);ok(pg.view,'list');ok(back,0)
tap(100,250);tap(100,200);ok(pg.name,'Иван Петров');ok(pg.words.length,0);mv(40,430,150,435)
pg=list();L.on({t:'list',on:true,items:six});tap(100,100);tap(100,200);const kept=pg.words.length;mv(40,430,150,435)
// ушёл к списку, пока ответ в пути: подтверждение стирает черновик
tap(100,100);tap(100,200);pg.words=[];sw('дома');b('send');o=L.out.at(-1);mv(40,430,150,435);ok(pg.head,'Sending…');tap(100,250);tap(100,200);ok(pg.view,'read');mv(20,200,150,205);L.on({t:'ok',n:o.n});ok(pg.head,'Sent');ok(JSON.parse(S.draft),'');again()
// вышел совсем, не дождавшись: номер ответа сохраняется
tap(100,100);tap(100,200);sw('дома');b('send');o=L.out.at(-1);pg.keep();pg.saveDraft();pg=list();L.on({t:'list',on:true,items:six});tap(100,100);tap(100,200);ok(pg.text(),'Дома');b('send');ok(L.out.at(-1).n,o.n);L.on({t:'ok',n:o.n});tap(100,300);ok(pg.view,'list');again()
// новое сообщение под пальцем не подменяет выбранное; при ответе экран не прыгает
pg.acted=0;pg.cardDown(0);dn(100,100);L.on({t:'new',item:it('z','Новый','!')});ok(pg.items[0].id,'a');up(100,100);pg.cardTap(0);ok(pg.head,'Мама');ok(pg.items[0].id,'z');tap(100,200);L.on({t:'list',on:true,items:six});ok(pg.view,'kb');mv(40,430,150,435);ok(pg.cards[0].who,'Мама')
pg.lastKb=0;pg.acted=0;ok(pg.onBackPress(),false);pg.onHide();await wait(600);ok(back,0);pg.onShow() // браслет закрыл сам: своего выхода уже нет
mv(20,200,150,205);await wait(600);ok(back,1);ok(pg.bye,true);ok(JSON.parse(S.exit),'app');pg=list();L.on({t:'list',on:true,items:six});back=0;mv(20,200,150,205);await wait(200);ok(back,1) // второй раз уже без ожидания
S.exit='';back=1
// список не хранится на браслете, повтор того же ничего не перерисовывает, убранное на телефоне исчезает сразу, запуск словарь не трогает
S.last='x';pg=list();ok(S.last,'""');ok(pg.cards.length,0);ok(pg.hint,'');await wait(750);ok(pg.hint,'Connecting to phone…');L.on({t:'list',on:true,items:six});ok(pg.hint,'');ok(pg.cards.length,5);ok(pg.keys.length,0);{const c=pg.cards;L.on({t:'list',on:true,items:six});ok(pg.cards===c,true)}
{const one=six.filter(x=>x&&x.id&&x.who&&x.text).slice(1);L.on({t:'list',on:true,items:one});ok(pg.cards.length,4);tap(100,100);ok(pg.view,'read');tap(100,200);ok(pg.view,'kb');const id=pg.to.id;L.on({t:'list',on:true,items:one.slice(1)});ok(pg.view,'kb');ok(pg.to.id,id);sw('привет');pg.press('send');ok(pg.sending.id,id)}
pg=list();L.on({t:'none'});ok(pg.cards.length,0);ok(pg.hint,'No connection to phone');ok(S.last,'""')
// нет связи, пустой список, нет доступа
pg=list();L.on({t:'none'});ok(pg.hint,'No connection to phone');L.out.length=0;tap(100,350);ok(L.out[0],'hi');ok(pg.hintBtn,'');L.on({t:'list',on:false,items:[]});if(!/access/.test(pg.hint))throw Error(pg.hint);L.on({t:'list',on:true,items:[]});ok(pg.hint,'No new messages');L.on({t:'list',items:[{},null,{id:'q'}]});ok(pg.cards.length,0)
// из уведомления: кнопка ведёт сразу к клавиатуре и один раз, самооткрытие не мешает писать
pg=list();L.on({t:'list',on:true,items:six,open:'b',write:true});ok(pg.view,'kb');ok(pg.name,'Иван Петров');mv(40,430,150,435);ok(pg.view,'list');L.on({t:'list',on:true,items:six,open:'b',write:true});ok(pg.view,'list')
L.on({t:'list',on:true,items:six,open:'a',write:false});ok(pg.view,'read');ok(pg.head,'Мама');tap(100,200);sw('дома');L.on({t:'list',on:true,items:six,open:'c',write:false});ok(pg.name,'Мама');ok(pg.text(),'Дома')
L.on({t:'list',on:true,items:six,open:'d',write:true});ok(pg.name,'D');ok(pg.words.length,0);mv(40,430,150,435);tap(100,100);tap(100,200);ok(pg.text(),'Дома');L.on({t:'list',on:true,items:six,open:'нет',write:true});ok(pg.view,'kb')
// ответил из уведомления: приложение закрывается само
S.draft='';globalThis.back=0;pg=list();L.on({t:'list',on:true,items:six,open:'a',write:true});ok(pg.view,'kb');sw('дома');b('send');L.on({t:'ok',n:L.out.at(-1).n});ok(pg.view,'done');await wait(1700);ok(back,1)
// язык берётся из сообщения; выключил: остаётся выбранный
const mix=[it('r','Кирилл','Привет, ты где?'),it('s','Sarah','See you at 7?')];pg=list();L.on({t:'list',on:true,items:mix});tap(100,250);tap(100,200);ok(pg.lang,'en');mv(40,430,150,435);tap(100,100);tap(100,200);ok(pg.lang,'ru');mv(40,430,150,435);pg.opt.auto=false;tap(100,250);tap(100,200);ok(pg.lang,'ru')
S.draft='';S.set='';S.lang='"ru"'
}
pg=open()
// границы экрана
for(const l of['ru','en','num']){pg.num=l==='num';if(l!=='num')pg.lang=l;pg.showKeys();for(const k of pg.keys)if(k.l<0||k.l+k.w>212||k.t+k.h>406)throw Error('за краем '+k.c)}pg.num=false
const css=src.match(/<style>([\s\S]*)<\/style>/)[1];for(const m of css.matchAll(/\{[^}]*\}/g)){const v=n=>+(m[0].match(new RegExp('[ {]'+n+': (\\d+)px'))||[0,0])[1];if(v('left')+v('width')>212||v('top')+v('height')>520)throw Error('за краем '+m[0])}
// точность с неточным пальцем
D.learn('ru',{});D.learn('en',{});let sd=5;const u=()=>(sd=sd*16807%2147483647)/2147483647,g=()=>Math.sqrt(-2*Math.log(u()))*Math.cos(6.2831853*u())
const V=JSON.parse(fs.readFileSync('/tmp/vocab.json','utf8'));for(const l of['ru','en']){const W=V[l].slice(0,2500).filter(w=>new Set(w).size>1);for(const mm of[.5,1]){let a=0,c=0,n=0,ms=Date.now();for(let i=0;i<W.length;i+=2){const q=[...W[i].replace(/ъ/g,'ь')].map(x=>({x:K[l][x].x+g()*mm*12.85,y:K[l][x].y+g()*mm*12.85})),z=D.decode(l,q);n++;if(z[0]===W[i])a++;if(z.includes(W[i]))c++}console.log(l,mm+' мм: сразу',Math.round(a/n*100)+'%','в тройке',Math.round(c/n*100)+'%',((Date.now()-ms)/n).toFixed(2)+' мс')}}
console.log('OK')
