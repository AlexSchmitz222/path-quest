// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// The parts of rang-und-leuchten.html that package 6b carries over to Kotlin. Read this file, not the page (it holds the sounds, 1 MB).
// "move" sets the transform of a moving group of rank_map.tsv, "grow" scales it about its foot, "calm" is: animations are off.

const LENGTH=[[4.4,5.4],[2.9,3.2],[4.8,6.8],[4.6,5.4],[6.8,4.2],[8.2,6.4],[6.8,6.2]];
function place(r,seldom=false,wait=0){if(scene&&scene.r!=r)pose(scene.r,false,null);rare=seldom;visitors();const s=scene={r,rare,start:performance.now()+wait,audio:null},key='place'+r+(rare?'b':'');s.done=new Promise(ok=>s.end=ok);pose(r,rare,calm?null:-1);
 setTimeout(()=>{if(scene!=s)return;play(key);if($('sound').checked)s.audio=playing},wait);
 (function step(){if(scene!=s)return s.end(false);const now=performance.now();if(s.audio&&!s.audio.paused&&s.audio.currentTime>0){const exact=now-s.audio.currentTime*1000;if(Math.abs(exact-s.start)>70)s.start=exact}
  const t=(now-s.start)/1000;if(t>=LENGTH[r][+rare]){scene=null;if(rare){rare=false;visitors()}pose(r,rare,null);return s.end(true)}
  if(!calm)pose(r,rare,t);requestAnimationFrame(step)})()}
// The same moments as core/PlaceMotion.kt.
const BRAKE=2.4,STOP=5.4,PUFFS=20,steamWay=t=>{const w=BRAKE+(STOP-BRAKE)/2,x=Math.max(0,Math.min(STOP,t));return x<BRAKE?x/w:1-(STOP-x)**2/(2*(STOP-BRAKE))/w};
const puffTimes=Array.from({length:PUFFS},(_,k)=>{let a=0,b=STOP;for(let i=0;i<24;i++){const m=(a+b)/2;steamWay(m)<(k+.5)/PUFFS?a=m:b=m}return a});
const calls=(t,a)=>{for(const [s,l] of a)if(t>=s&&t<s+l)return Math.sin(Math.PI*Math.min(1,(t-s)/l))**.4;return 0},ring=(t,a)=>{let x=0;for(const s of a)if(t>=s)x+=Math.exp(-(t-s)*2.6)*Math.sin((t-s)*13);return x};
const move=(id,v)=>$(id)?.setAttribute('transform',v),grow=(id,k)=>move(id,`scale(${1+k*.07} ${1+k*.16})`); // from its feet, see .in
// The notes are the ones that are played: one for every tone, with its real length (an eighth, a quarter or a half note), set as
// high as on a staff and as far apart as they follow each other. A step is half a note head, as on paper.
const steps=(f,lowest)=>Math.round(7*Math.log2(f/lowest)),
 BELL=[[.02,830.6],[.5,659.3],[1.45,830.6],[1.93,659.3]].map(([s,f],i)=>({s,end:s+2.4,step:steps(f,659.3),eighths:i%2?4:2,to:466+s*24,from:488,y:531,strong:1})),
 // The alphorn: one melody that drifts away to the left of its mountain; the echo follows three eighths later from the other one.
 ALP=[[0,3,2],[2,4,2],[4,5,2],[6,6,2],[8,4,4],[12,6,1],[13,8,1],[14,6,4],[18,5,1],[19,6,1],[20,5,4],[24,3,2],[26,4,4]],
 HORN=[0,1].flatMap(far=>ALP.map(([at,o,eighths])=>{const s=.02+(at+3*far)*.215;return{s,end:Math.min(s+1.9,8.1),step:steps(o,3),eighths,from:far?930:690,y:far?402:468,speed:far?85:118,strong:far?.55:1}}));
function float(list,t,width){[...$('notes').children].forEach((e,i)=>{const n=list[i];if(!n||t==null||t<n.s||t>=n.end){e.setAttribute('opacity',0);return}
 const a=t-n.s,rise=1-(1-Math.min(1,a/(n.speed?.35:.7)))**3,size=width*.0034*(n.strong<1?.7:1),k=size*(.5+.5*Math.min(1,a/(n.speed?.2:.35)));
 e.setAttribute('opacity',Math.min(1,a/.12,(n.end-t)/.6)*n.strong);e.firstChild.setAttribute('d',NOTE[n.eighths]);
 // They bob up and down together, so that their heights stay true to each other.
 const x=n.speed?n.from-n.speed*a:n.from+(n.to-n.from)*rise,lift=n.speed?width*.004*Math.sin(t*2.2):width*.012*t;
 e.setAttribute('transform',`translate(${x} ${n.y-(size*(8+4*n.step)+lift)*rise})rotate(${Math.sin(t*3)*5})scale(${k})translate(-12 -17)`)})}
// Shape of a drop: M0-13C3-5 4.5-1 4.5 3A4.5 4.5 0 0 1-4.5 3C-4.5-1-3-5 0-13z; there are 36 of them.
// Rain from the cloud over the mountains. A drop is seen only if it left the cloud after the rain began.
const RAIN=6.4,part=x=>x-Math.floor(x);
function rain(t){[...$('rain').children].forEach((e,i)=>{const lasts=.6+.25*part(i*.37),u=t==null||t<0?-1:part(t/lasts+part(i*.56984)),wet=Math.max(0,Math.min(1,t/.8,(RAIN-t)/1.6));
 if(u<0||t-u*lasts<0){e.setAttribute('opacity',0);return}
 const ground=590+120*part(i*.31);e.setAttribute('opacity',Math.min(1,(1-u)*7)*wet*.9);e.setAttribute('transform',`translate(${722+146*part(i*.754877)-24*u} ${438+(ground-438)*u**1.25})rotate(8)`)})}
// t: seconds into the sound, before it below 0, null when nothing happens.
function pose(r,rare,t){float(rare?[]:r==0?BELL:r==5?HORN:[],t,box[r][2]);const on=t!=null,T=on?t:99,puff=(c,a,x,y,big)=>{const o=c&&a>=0&&a<1.8;c?.setAttribute('r',o?5+a*big:0);c?.setAttribute('cx',x);c?.setAttribute('cy',y);c?.setAttribute('opacity',o?.85*(1-a/1.8):0)};
 if(r==0){move('home',on&&!rare?`rotate(${ring(T,[.02,.5,1.45,1.93])*1.5} 488 556)`:'');if(rare){const u=Math.max(0,Math.min(1,(T-1.5)/3.2)),x=446+u*48,shake=T>1.15&&T<4.9?Math.sin(T*90)*.5:0,pull=[.1,.75].some(p=>T>=p&&T<p+.3)?-1.5:0;move('mower',`translate(${x+pull} ${shake})`);$('mown').setAttribute('d',`M441 590H${x-9}V604H441z`)}}
 if(r==1){grow('cock',rare?0:calls(T,[[.05,.17],[.28,.2],[.54,.16],[.75,1.3]]));grow('cow',rare?calls(T,[[.05,2.2]])*.6:0)}
 if(r==2){const beat=.52,notes=[0,1,1.75,2,4,5,5.75,6].map(b=>.05+b*beat);let sway=0;if(rare)for(const n of notes)if(T>=n)sway=Math.exp(-(T-n)*4);
  move('church',!on?'':rare?`translate(462 424)scale(${1+sway*.03} ${1+sway*.07})translate(-462 -424)`:`rotate(${ring(T,[.02,1.12,2.22])*1.6} 462 424)`);
  map.querySelectorAll('.heart').forEach((h,i)=>{const a=T-(.05+[1,4,6][i]*beat),u=Math.max(0,Math.min(1,a/2.6));h.setAttribute('opacity',a<0?0:Math.min(1,a*1.6));h.setAttribute('transform',`translate(${Math.sin(u*3)*3} ${26-26*u*(2-u)})`)})}
 if(r==3){grow('owl',rare?0:calls(T,[[.1,.85],[1.85,.14],[2.15,1.35]]))}
 if(r==3&&rare){const c=calls(T,[[.05,2.9]]);move('wolf',`translate(236 512)rotate(${-5*c+Math.sin(T*27)*.5*c})scale(1 ${1+.09*c})translate(-236 -512)`);
  [...$('howl').children].forEach((p,i)=>{const a=((T-.15-i*.45)%1.35+1.35)%1.35/1.35,on2=on&&T>.15+i*.45&&T<2.9,q=7+a*30,m=(d,l)=>`${214+Math.cos(d)*l} ${440+Math.sin(d)*l}`;p.setAttribute('d',`M${m(-2.9,q)}A${q} ${q} 0 0 1 ${m(-1.7,q)}`);p.setAttribute('opacity',on2?Math.sin(Math.PI*a):0)})}
 if(r==4){const w=on&&!rare?steamWay(t):1,x=-531*(1-w);move('steam',`translate(${x} 0)`);const c=[...$('smoke').children];c.forEach(e=>e.setAttribute('r',0));if(on&&!rare)puffTimes.filter(p=>p<=t&&t-p<1.8).slice(-c.length).forEach((p,i)=>puff(c[i],t-p,623-531*(1-steamWay(p))-(t-p)*14,860-(t-p)*34,9));
  if(on&&!rare&&t>STOP)puff(c[c.length-1],(t-STOP)*1.2,631,892,16);if(on&&!rare&&((t>.05&&t<.4)||(t>.55&&t<2)))puff(c[0],.25+Math.sin(t*40)*.03,599+x,858,14);
  if(rare)move('express',`translate(${on?(t-1.7)*820:0} 0)`)}
 if(r==5){rain(rare?t:null);const f=T-.6,b=$('bolt');b?.setAttribute('opacity',on&&((f>=0&&f<.12)||(f>.2&&f<.5)||(f>2&&f<2.15))?1:0)}
 if(r==6){const u=on?Math.max(0,Math.min(1,(t+.9)/3)):1,e=1-(1-u)**2,horn=on&&!rare&&t>2.1&&t<4.7,swell=on?Math.exp(-((t-1.3)**2)*2)+Math.exp(-((t-3.8)**2)*2):0;
  move('ship',`translate(${-190*(1-e)+(horn?Math.sin(t*70)*.7:0)} ${40*(1-e)-swell*7})rotate(${swell*2.5} 120 96)`);const c=[...$('horn').children];c.forEach((k,i)=>{const a=on&&!rare?(t-2.1-i*.33):-1;puff(k,i*.33<2.6?a:-1,-10-a*10,-56-a*26,13)});
  const d=(on?t:2.4)-2.4;if(rare)move('plane',`translate(${430+d*330} ${250-d*70})rotate(-12)scale(${1.2+1.5/(1+d*d*1.4)})`)}}

// Material Design Icons by Pictogrammers (Apache-2.0): "music-note-eighth" (moved by 2), "music-note-quarter", "music-note-half"; the middle of the head is 12, 17
const NOTE={1:'M14 3V13.550C13.410 13.210 12.730 13 12 13C9.790 13 8 14.790 8 17S9.790 21 12 21 16 19.210 16 17V7H20V3H14Z',2:'M14 3V13.560C13.410 13.210 12.730 13 12 13C9.790 13 8 14.790 8 17S9.790 21 12 21 16 19.210 16 17V3H14Z',4:'M16 3H14V13.560A3.960 3.960 0 0 0 12 13A4 4 0 1 0 16 17V3M12 19A2 2 0 1 1 14 17A2 2 0 0 1 12 19Z'};

// The camera of every rank: middle x, y and width of the square.
const box=[[522,528,170],[515,492,250],[446,480,390],[430,570,500],[566,622,755],[500,500,1000],[500,500,1000]];

// How far the roads of a rank are coloured: s = rank of the road, r = own rank, f = share of the way to the next one.
//  x = s<r ? 1 : s==r ? f : 0;   the main road (last of its rank) to x, side road i of k roads to clamp(x*k-i, 0, 1)
// The dot "me" stands on the main road of rank min(5, r) at that share: radius 9, edge 4, both times width of the camera / 480.

// The glow. N.near and N.all are zoom factors here, package 6b uses widths in metres instead.
// On dark ground the roads shine, on light ground they glow like embers on paper: the middle of the line is the darkest there.
const GLOW={dark:{ground:'#130d09',grey:'#4a3b30',net:'#7a5636',netAlpha:.55,halo:'#ff9d2e',halos:[[12,.10],[6,.25]],core:'#ffe2b0',line:2.4},
 light:{ground:'#fff8ec',grey:'#e4d6c6',net:'#c9a888',netAlpha:.7,halo:'#ff8a1f',halos:[[14,.14],[7,.38]],after:'#ffb768',core:'#c23c00',line:2.6}};
// Opaque on light ground, otherwise the round ends of two pieces show as dark dots where they overlap.
const mix=(a,b,u)=>'#'+[1,3,5].map(i=>Math.round(parseInt(a.substr(i,2),16)*(1-u)+parseInt(b.substr(i,2),16)*u).toString(16).padStart(2,'0')).join('');
// t: seconds, great: the long one
function frame(t,great){const G=GLOW[$('light').checked?'light':'dark'],N=$('none').checked?small:big,T=great?6.8:3.2,b=cv.getBoundingClientRect(),d=Math.min(3,devicePixelRatio||1);if(cv.width!=Math.round(b.width*d)){cv.width=Math.round(b.width*d);cv.height=Math.round(b.height*d)}
 const zoom=great?N.near*Math.pow(N.all/N.near,ease(lim((t-1)/3.6))):N.near,K=cv.width/868*zoom,H=cv.height/(cv.width/868),pull=great?ease(lim((t-1)/3.6)):0,X=N.mid[0]+(434-N.mid[0])*pull,Y=N.mid[1]+(H/2-N.mid[1])*pull;
 const dark=Math.min(lim(t/.35),lim((T-t)/.6));cx.setTransform(1,0,0,1,0,0);cx.clearRect(0,0,cv.width,cv.height);cx.globalAlpha=dark*(G==GLOW.light?1:.985);cx.fillStyle=G.ground;cx.fillRect(0,0,cv.width,cv.height);
 cx.setTransform(K,0,0,K,cv.width/2-X*K,cv.height/2-Y*K);cx.lineCap=cx.lineJoin='round';const px=cv.width/372/K;
 cx.globalAlpha=dark*.5;cx.strokeStyle=G.grey;cx.lineWidth=1*px;cx.stroke(N.g);
 cx.strokeStyle=G.net;cx.lineWidth=1.8*px;cx.globalAlpha=dark*G.netAlpha;for(const p of N.r)if(p)cx.stroke(p);
 const front=great?Math.pow(lim(t/4.9),1.7)*1250:lim(t/2.6)*620,w=great?260:230,all=great?lim((t-4.7)/.35)*(1-.45*lim((t-5.2)/1.2)):0;
 for(let n=0;n<N.r.length;n++){const p=N.r[n];if(!p)continue;const x=(front-n*8)/w,wave=x<=0?0:Math.min(1,x*8)*Math.max(0,1-x),a=Math.max(wave,x>0?.28:0,all);if(a<=0)continue;
  cx.strokeStyle=G.halo;for(const [lw,al] of G.halos){cx.globalAlpha=dark*al*a;cx.lineWidth=lw*px;cx.stroke(p)}
  cx.strokeStyle=G==GLOW.light?mix(G.after,G.core,a):G.core;cx.lineWidth=G.line*px;cx.globalAlpha=G==GLOW.light?dark:dark*a;cx.stroke(p)}
 return t<T}
