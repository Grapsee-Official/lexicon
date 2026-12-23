// Heron Hall • 800 by 960 floor coordinates shared with Ground and HallWriting.
// Layered master and offline Android plate. Run from the repository root.
import {writeFileSync} from 'node:fs'
import {execFileSync} from 'node:child_process'
let seed = 3722
const rnd = (n=1) => (seed=seed*16807%2147483647)/2147483647*n
const pick = a => a[Math.floor(rnd(a.length))]
const ink='#381f22', brass='#d49b50', white='#ffeab6'
let s = '<svg xmlns="http://www.w3.org/2000/svg" width="800" height="960" viewBox="0 0 800 960" stroke-linejoin="round" stroke-linecap="round">\n'
const attrs=(c,b,w,o)=>' fill="'+c+'" stroke="'+b+'" stroke-width="'+w+'" opacity="'+o+'"/>\n'
function p(d,c,b='none',w=1,o=1){s+='<path d="'+d+'"'+attrs(c,b,w,o)}
function l(d,b=ink,w=1,o=1){p(d,'none',b,w,o)}
function r(x,y,a,h,c,b='none',w=1,rad=0,o=1){s+='<rect x="'+x+'" y="'+y+'" width="'+a+'" height="'+h+'" rx="'+rad+'"'+attrs(c,b,w,o)}
function e(x,y,a,h,c,b='none',w=1,o=1){s+='<ellipse cx="'+x+'" cy="'+y+'" rx="'+a+'" ry="'+h+'"'+attrs(c,b,w,o)}
function at(x,y,z,fn,rot=0,sy=z){s+='<g transform="translate('+x+' '+y+') rotate('+rot+') scale('+z+' '+sy+')">\n';fn();s+='</g>\n'}
function layer(id,fn){s+='<g id="'+id+'">\n';fn();s+='</g>\n'}
const url=id=>'url(#'+id+')'
s+='<defs>'
function grad(id,colors,dir='down'){
 const type=dir==='round'?'radialGradient':'linearGradient'
 s+='<'+type+' id="'+id+'" '+(dir==='across'?'':dir==='down'?'x2="0" y2="1"':'')+'>'
 colors.split(' ').forEach((col,i,a)=>{let [c,opacity=1]=col.split('/');s+='<stop offset="'+i/(a.length-1)+'" stop-color="#'+c+'" stop-opacity="'+opacity+'"/>'})
 s+='</'+type+'>'
}
grad('wood','ba6d36 8c4226 653123 884624 522922','across')
grad('oak','a95c34 dc9253 f7b662 b5743d')
grad('marble','8a6151 c39470 dfb783 c99c77 966849')
grad('column','38202a 754031 c7844b 805135 472332','across')
grad('dawn','72b5be c8ecdc fff5c0 ffd484')
grad('rug','531f2a 923828 b04331 822a27 521827','across')
grad('glow','fffcca/1 ffc957/.6 ff8525/.18 ff9126/0','round')
grad('haze','fff9ce/.68 fff0bd/.22 ffda99/0','round')
grad('dark','23141c/.85 301a20/.57 46232a/0','round')
grad('edge','281931/0 281528/0 211326/.31','round')
grad('paper','ffecb7 f6cf85 c68241')
s+='</defs>'
function diamond(x,y,a,h,c,b,w){p(`M${x-a} ${y}l${a} ${-h} ${a} ${h} ${-a} ${h}Z`,c,b,w)}
function star(x,y,a,c){
 at(x,y,a,()=>p('M0 -1 L.19 -.23 1 0 .19 .23 0 1 -.19 .23 -1 0 -.19 -.23Z',c))
}
function post(x,top,h,w){
 r(x-w*.5,top,w,h,url('column'),ink,2)
 for(const y of [top,top+9,top+h-18,top+h-7]){
  r(x-w*.7,y,w*1.4,8,url('wood'),ink,1,2)
  r(x-w*.68,y,w*1.36,2,brass)
 }
}
function window(x,y,a){
 at(x,y,a,()=>{
  const arch='M-31 187V64Q-31 27 0 0Q31 27 31 64V187Z'
  p(arch,url('dawn'),'#35232a',22);p(arch,url('dawn'),'#ce9054',13)
  p(arch,url('dawn'),'#643934',6)
  for(let n=0;n<4;n++){
   const t=n*30+63
   l(`M-29 ${t}l29 27 29 -27M-29 ${t+27}l29 -27 29 27`,'#816146',1.7)
   diamond(0,t,5,7,'#dd9c43','#815442',1)
  }
  l('M0 3V187M-29 58H29M-29 125H29M-16 187V70Q-16 44 0 35Q16 44 16 70V187','#745048',3)
  e(0,33,11,14,'#de8850','#794132',3);star(0,33,10,white)
  e(0,97,90,166,url('haze'))
 })
}
function heron(x,y,a){
 at(x,y,a,()=>{
  p('M-5 21L-6 34L-14 34M2 20V34H8','none',brass,2)
  p('M-4 12Q-16 5 -5 -9Q1 -18 -8 -20L-21 -21L-10 -24Q6 -33 4 -17C3 -9 -11 -5 -4 2Q11 -3 21 24L9 20Q-6 26 -9 12Z',white,ink,1)
  p('M-4 6Q9 2 19 23L0 16L8 18Z',brass);e(-6,-24,1.6,1.6,ink)
 })
}
function books(x,y,n){
 for(let i=0;i<n;i++){
  const h=12+rnd(16),w=5+rnd(6)
  at(x,y,1,()=>{
   r(0,-h,w,h,pick(['#655343','#3b504c','#733a31','#3a3433','#a25531','#836244']),ink,.8,1)
   r(1,-h+3,w-2,1,brass);r(1,-4,w-2,1,brass)
   r(1,-h+1,1,h-1,'#edc280','none',1,0,.35)
  },rnd(6)-3)
  x+=w+1
 }
}
function shelf(x,y){
 r(x,y,166,157,'#321f21',ink,3)
 for(let j=1;j<=4;j++){
  books(x+6,y+36*j,16)
  r(x,y+36*j,166,8,url('wood'),ink)
  r(x,y+36*j,166,1.6,brass)
 }
 post(x,y,162,12);post(x+166,y,162,12)
}
function board(){
 r(610,63,166,139,url('wood'),ink,4,6)
 r(618,71,150,122,'#7d472f','#d5984e',2)
 for(let i=0;i<9;i++)at(626+i%3*45,76+Math.floor(i/3)*38,1,()=>{
  r(2,3,37,36,ink)
  p('M0 0H37L35 30 31 34 24 33 10 35 2 33Z',url('paper'),'#704535',.8)
  r(6,6,24,2,ink)
  for(let j=0;j<4;j++)r(6,12+j*4,rnd(8)+15,1,'#825b3b')
  e(28,28,4,4,'#8d2722');e(19,1,2,2,brass,ink)
 },rnd(13)-6)
}
function lamp(x,y,a=1){
 at(x,y,a,()=>{
  if (y < 300) l('M0 -300V-30',ink,3)
  e(0,-28,6,8,'none',brass,2)
  p('M-17 -15L0 -26 17 -15 11 12 0 22 -11 12Z','#55322c',ink,2)
  p('M-13 -13H13L9 10H-9Z','#ffeda3',brass,2)
  l('M-6 -13L-4 10M6 -13L4 10M-17 -14H17M-12 11H12',ink,2)
  e(0,0,65,65,url('glow'));star(0,-1,11,'#fffbc7')
 })
}
layer('upper-gallery',()=>{
 r(0,0,800,295,'#624034')
 for(let i=0;i<14;i++)for(let j=-1;j<21;j++)
  r(41*j+i%2*19,19*i,40,18,pick(['#815842','#926348','#7b4d39','#9b7354']),'#503433',1,2)
 shelf(23,46);board()
 for(let i=-2;i<=2;i++)window(400+i*68,-49+Math.abs(i)*18,1)
 for(const x of [222,578]){
  p(`M${x-25} 0v148l25 38 25 -38V0`,'#224345','#47272b',3)
  p(`M${x-21} 0v147l21 31 21 -31V0`,'none',brass,2)
  diamond(x,83,21,41,'#294e4c',brass,1.6);heron(x,83,.84)
 }
 for(const x of [9,196,604,791])post(x,-16,260,21)
 for(const mirror of [false,true])at(mirror?800:0,0,mirror?-1:1,()=>{
  l('M4 125 Q3 12 157 1H206 Q311 -1 403 -68',ink,30)
  l('M4 125 Q3 12 157 1H206 Q311 -1 403 -68','#8a4b2c',22)
  l('M11 135 Q15 22 157 11H206 Q311 9 403 -58',brass,3)
  r(0,196,335,41,url('wood'),ink,2)
  for(let j=0;j<15;j++)post(13+j*22,180,40,7)
  r(0,173,336,10,url('oak'),ink,2)
  r(0,220,332,12,url('oak'),ink,2)
 },0,1)
 e(392,90,263,195,url('haze'))
})
layer('limestone',()=>{
 r(0,232,800,730,url('marble'))
 function tile(i,j){
  let y=233+j*19+j*j*.64
  return [400+i*(29+(y-233)*.041),y].join(' ')
 }
 for(let j=0;j<23;j++)for(let i=-16;i<=16;i+=2){
  const k=i+j%2
  p('M'+[tile(k,j),tile(k+1,j+1),tile(k,j+2),tile(k-1,j+1)].join('L')+'Z',
    pick(j%2?['#c69a78','#cb9b72','#be926d']:['#e5b886','#d9ae85','#d4a47a']),'#88664e',1)
  l('M'+tile(k-1,j+1)+'L'+tile(k,j)+'L'+tile(k+1,j+1),white,1.5,.64)
  if(j%2===0)diamond(...tile(k,j+2).split(' ').map(Number),5+j*.22,4+j*.15,'#795446')
 }
 for(const x of [13,787]){
  for(const y of [230,410,656,846]){
   e(x,y+38,86,44,url('dark'))
   post(x,y-14,87,42)
  }
 }
 e(399,239,451,62,url('dark'))
 p('M340 219H460L570 960H230Z',url('rug'),'#45212a',4)
 for(const sign of [-1,1])for(let j=0;j<4;j++){
  l(`M${400+sign*(55-j*3)} 220 L${400+sign*(160-j*8)} 960`,j===2?'#6d2325':'#d99e56',j===1?4:1.5)
 }
 for(let j=0;j<44;j++){
  const y=227+j*9+j*j*.21
  for(const sign of [-1,1]){
   let size=3+(y-220)*.006
   diamond(400+sign*(49+(y-220)*.123),y,size,size*1.3,brass)
  }
 }
 for(let j=0;j<7;j++)at(400,374+j*91,.75+j*.08,()=>{
  diamond(0,0,54,44,'none','#bb693e',2)
  diamond(0,0,43,36,'none','#6b2024',2)
  star(0,0,30,'#be6936')
  star(0,0,16,'#e2a355')
  for(const m of [-1,1])at(0,0,m,()=>l('M24 0C49 -22 74 -17 67 0C62 15 49 1 60 -3M42 11Q64 35 75 11','#e9ab61',1.8,.68))
 })
 for(let j=0;j<9;j++){
  const y=219+j*16, a=66+j*4
  r(400-a-18,y,2*a+36,17,url('oak'),ink,1)
  r(400-a+7,y,2*a-14,16,url('rug'))
  r(400-a+7,y+9,2*a-14,7,ink,'none',0,0,.49)
  for(const x of [400-a+11,400+a-15])r(x,y,4,15,brass)
  r(400-a-18,y,2*a+36,2,white,'none',1,0,.62)
 }
 for(const sign of [-1,1]){
  const x=400+sign*87
  for(let j=0;j<6;j++)post(x+sign*j*8,176+j*26,58,10)
  for(const [c,w] of [[ink,16],['#93512f',12],[brass,3]])l(`M${x} 177l${sign*42} 133`,c,w)
  post(x+sign*42,299,71,18);e(x+sign*42,291,11,12,brass,ink,2)
 }
})
function bench(x,y,w,h){
 e(x+8,y+41,w*.73,49,url('dark'))
 at(x,y,1,()=>{
  const a=w/2
  for(const u of [-a+14,a-14])post(u,8,39,17)
  r(-a,3,w,36,url('wood'),ink,3,3)
  for(let i=-a+12;i<a-31;i+=39){
   r(i,10,34,23,'#582725','#c98146',1.7,3)
   diamond(i+17,21,13,9,'#884026','#371e20',1)
   e(i+17,21,3,3,brass,ink)
  }
  p(`M${-a} ${7-h}H${a}L${a+9} 15v8H${-a-9}V15Z`,url('oak'),ink,2.7)
  for(let i=0;i<50;i++){
   const u=rnd(w-28)-a+1
   const t=11-rnd(h-5)
   l(`M${u} ${t}q10 ${rnd(3)-1.5} 26 0`,i%2?white:ink,1,.28)
  }
  l(`M${-a-8} 15H${a+8}`,ink,2);l(`M${-a-7} 17H${a+7}`,white)
 })
}
function candle(x,y){
 e(x,y,10,4,brass,ink,1.5)
 r(x-4,y-23,8,22,'#ffdb93','#814526',1,2)
 p(`M${x} ${y-24}q-6 -2 1 -14q6 13 -1 14`,'#fffa98','#d8802d')
 e(x,y-29,36,40,url('glow'))
}
function mug(x,y){
 e(x+7,y-4,6,5,'none',ink,3)
 r(x-7,y-14,14,16,'#753f2e',ink,1,3)
 e(x,y-13,7,4,ink,'#e6af63',1.5);l(`M${x-4} ${y-8}v6`,brass,2)
}
function sword(x,y,rot){
 at(x,y,1,()=>{
  p('M-6 -42L0 -59L6 -42V14H-6Z','#bed1cc',ink,1.8)
  p('M0 -55L5 -41V14H0Z','#587079')
  r(-3,16,6,22,'#7e462f',ink,2)
  r(-15,12,30,6,brass,ink,1.5,2)
  diamond(0,15,6,7,'#0f4546',brass,2);e(0,40,5,5,brass,ink,2)
 },rot)
}
layer('supper-and-armoury',()=>{
 for(let i=0;i<3;i++){
  const x=94+i*60
  post(x,255,52,24)
  r(x-21,256,42,40,url('wood'),ink,2,8)
  r(x-16,262,32,24,'#803a27',brass,1.5,6)
 }
 bench(154,339,182,56)
 for(let i=0;i<3;i++){
  let x=94+i*60
  e(x,331,22,13,'#53352d');e(x,328,21,13,'#ecdaae',ink)
  e(x,328,16,9,'#a6421d','#bf9464',2)
  for(let j=0;j<6;j++)e(x-8+rnd(16),325+rnd(6),3,2,pick(['#ffce62','#7a792d','#ffc08c']))
  mug(x+17,312)
  l(`M${x-23} 322v15`,ink,2);e(x-23,319,3,5,'#b4ab88',ink)
 }
 candle(73,315);e(198,302,19,9,'#d99440',ink,1.5)
 for(let k=0;k<3;k++)l('M'+(186+k*9)+' 298l5 7',white,2)
 e(635,359,140,51,url('dark'))
 r(547,263,177,95,url('wood'),ink,3,8)
 for(let j=0;j<6;j++)sword(563+j*29,306,j<3?-3:3)
 for(let y of [281,340,356])r(539,y,192,13,url('oak'),ink,2,3)
 for(let x of [548,721])post(x,258,119,14)
 p('M591 286L635 265L679 286Q681 334 635 354Q590 335 591 286Z','#21474a',ink,6)
 p('M595 288L635 270L675 288Q677 331 635 351Q594 332 595 288Z','none',brass,4)
 heron(635,305,1.1)
})
function face(hair, master, iris, pose) {
  const skin='#e7a173',shade='#aa6443'
  const down=pose===0
  e(0,-5,26,26,hair,ink,2)
  if(!master){
   if(iris)p('M-20 -14Q-34 -9 -24 17Q-17 27 -24 39Q-7 36 -8 17L18 14Q27 26 20 35Q40 20 24 -10Z',hair,ink,2)
   else for(let i=0;i<8;i++)e(-15+rnd(23),-25+rnd(9),10,11,hair,ink,1.5)
  }
  p('M-19 -10Q-17 -23 3 -21Q21 -19 19 2L16 15Q13 22 1 25Q-14 22 -18 8Z',skin,ink,1.7)
  p('M-17 -8L-12 -2Q-13 14 1 24Q-18 21 -17 -8',shade)
  p('M-20 7Q-34 -19 -10 -26Q12 -34 22 -17Q27 -7 19 6Q17 -11 6 -16Q0 -5 -14 -3L-8 -11Q-20 -6 -20 7Z',hair,ink,1.5)
  l('M-19 -10Q-8 -24 3 -20M7 -21Q17 -19 19 -11',master?white:iris?'#e8944b':'#925742',2.3)
  for(const m of [-1,1])at(0,0,m,()=>{
   l(down?'M5 1Q11 -2 15 0':'M5 -2Q11 -6 15 -2','#542e25',1.5)
   if(pose===1)l('M4 5Q10 9 16 4',ink,1.8)
   else if(down){
    p('M4 6Q8 5 15 4Q10 10 4 6Z',white,ink,.6)
    e(8,6,2,1.3,ink)
    l('M4 5Q9 6 16 3',ink,1.6)
   }else{
    p('M4 5Q9 -2 15 3Q12 10 4 5Z',white,ink,.8)
    e(9,4,2.6,3,ink);e(8,3,.95,1,'#fff')
    l('M4 5Q8 -1 16 2',ink,1.4)
   }
   if(!master)e(13,10,3.5,1.5,'#ce6b57','none',1,.55)
  },0,1)
  l('M0 6L-1 11 1 11',shade,1.1)
  if(master)p('M-18 7L-9 14L0 12L9 14L18 7Q18 26 0 33Q-16 28 -18 7Z',hair,ink)
  if(pose===3)p('M-5 15Q0 16 5 14Q2 22 -5 15Z','#952f21',ink,1)
  else l(down?'M-3 16L3 16':'M-4 16Q0 19 5 15',ink,1.6)
}
function staff(coat,master,iris){
 // Independent shoulder contours, neck, held sleeve and fingertips. Writing arm is native.
 const skin='#e7a173',shirt='#f8deb0',shade='#aa6443'
 p('M-39 -20Q-43 -51 -27 -57L-12 -63H12L29 -55Q42 -50 39 -17Z',shirt,ink,2)
 p('M-23 -56L-15 -57 -11 -40H15L18 -58 24 -57 21 -16H-22Z',coat,ink,2)
 p('M-11 -70L11 -70V-56L0 -45 -11 -56Z',shade,ink)
 p('M-14 -58L0 -46 12 -58 17 -50 7 -41 0 -46 -10 -41 -19 -49Z',shirt,ink)
 if(master || iris) p('M-33 -53L-14 -61Q0 -43 13 -61L34 -52L21 -33L0 -43 -21 -31Z',coat,brass,2)
 diamond(0,-43,5,6,brass,ink,1)
 // Heads use a separate exposure sheet for independent eyelines and dialogue.
}
function counter(x,y,z,coat,master=false,iris=false){
 at(x,y,z,()=>{
  r(-32,-92,64,77,'#753626',brass,4,14)
  staff(coat,master,iris)
  bench(0,0,213,38)
  p('M-42 -21Q-21 -26 0 -20Q24 -25 42 -21L46 10Q18 8 0 14Q-22 9 -46 10Z',url('paper'),ink,1.7)
  l('M0 -20V13','#8c542d',1.6)
  for(let j=0;j<4;j++)l('M5 '+(j*7-15)+'h30','#a15c35',.9)
  p('M30 -45Q38 -48 42 -39Q52 -29 45 -18L35 -9L23 -13L32 -26Z',white,ink,1.7)
  p('M34 -17Q44 -20 41 -11L30 0Q22 3 18 -4L22 -11Z','#e7a173',ink,1.7)
  l('M28 -8L21 -4M32 -5L25 -1','#854129',1.1)
  for(let j=0;j<3;j++)at(71,-1-j*6,1,()=>{
   r(-18,-12,37,18,j===2?coat:'#793621',ink,1.5,2)
   r(-16,0,32,4,'#d9ae72');diamond(0,-6,6,3,brass)
  },j*6-5)
  r(-76,-13,16,15,'#13272b',ink,1.5,3);e(-68,-14,8,4,ink,brass,1.4)
  candle(-91,-9)
 },0)
}
layer('registers',()=>{
 counter(400,173,.75,'#254346',true)
 counter(178,572,1,'#335149')
 counter(613,572,1,'#963729',false,true)
})
function plant(x,y,z){
 at(x,y,z,()=>{
  e(4,4,93,28,url('dark'))
  p('M-36 -54L-26 -5Q0 7 26 -5L36 -54Z',url('wood'),ink,2)
  e(0,-53,39,12,ink,'#c97c44',5)
  l('M-32 -36Q0 -25 32 -36',brass,3)
  for(let j=0;j<19;j++){
   at(0,-53,.5+rnd(.7),()=>{
    const h=39+rnd(59)
    l('M0 0Q-17 -39 0 '+(-h),'#35422b',2)
    for(let i=0;i<4;i++)at(-7,-h*(i+1)/5,.5+rnd(.55),()=>{
     p('M0 0Q-5 -25 11 -33Q20 -16 0 0Z',pick(['#34452e','#728338','#466044','#a09d43']),'#293326',1)
     l('M0 0L9 -27','#e4c474',.8)
    },i%2?30:-60)
    if(j%4===0)for(let k=0;k<5;k++)at(0,-h,1,()=>e(0,-6,3,6,white,'#ae7735',.8),k*72)
   },rnd(168)-84)
  }
 })
}
layer('south-portal',()=>{
 for(const mirror of [false,true])at(mirror?800:0,0,mirror?-1:1,()=>{
  p('M0 865L212 865 312 960H0Z',url('wood'),ink,5)
  for(let i=0;i<4;i++)r(12+i*47,874,38,91,'#592b27',brass,2,5)
  post(200,827,115,43)
  plant(100,891,1.28)
  plant(38,519,.72)
  lamp(30,206,.83)
  lamp(59,71,.83)
  lamp(205,832,1.1)
 },0,1)
})
layer('window-light',()=>{
 for(let n=0;n<5;n++){
  const x=264+68*n
  p(`M${x-23} 0h45L${x-300} 835h-155Z`,'#fff3b1','none',1,.055)
 }
 for(let j=0;j<1100;j++){
  const x=rnd(800),y=rnd(950)
  if((x+y*.5)%68<38 && x+y*.5<640)e(x,y,rnd(1.7),rnd(2),white,'none',1,rnd(.55))
 }
 r(0,0,800,960,url('edge'))
})
function render(name, width, lines){
 const svg='art/heron-hall/'+name+'.svg'
 writeFileSync(svg,lines.replace(/(\d+\.\d{2})\d+/g,'$1')+'</svg>\n')
 const png=execFileSync('rsvg-convert',['-w',width.toString(),svg],{maxBuffer:16e6})
 execFileSync('magick',['png:-','-quality','96','native/android/app/src/main/res/drawable-nodpi/heron_'+name+'.webp'],{input:png})
}
const architecture=s
s='<svg xmlns="http://www.w3.org/2000/svg" width="320" height="240" viewBox="0 0 320 240" stroke-linejoin="round" stroke-linecap="round">\n'
const cast=['#432625','#9d4223','#a6a093']
for(let row=0;row<3;row++)for(let pose=0;pose<4;pose++)
 layer(['nell','iris','master'][row]+'-'+['pen','blink','look','answer'][pose],()=>{
  at(40+pose*80,40+row*80,1,()=>face(cast[row],row===2,row===1,pose))
 })
render('clerks',640,s)
render('hall',1600,architecture)
