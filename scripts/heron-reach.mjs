// Rebuild from Azgaar FMG's full JSON export. The ship and its ink trail share one survey.
import {readFileSync, writeFileSync} from 'node:fs'
import {execFileSync} from 'node:child_process'
import assert from 'node:assert/strict'
import {gunzipSync} from 'node:zlib'
const source = process.argv[2] ? readFileSync(process.argv[2]) :
    gunzipSync(readFileSync('art/heron-reach/HeronReach.json.gz'))
const {pack:p,info} = JSON.parse(source)
const res='native/android/app/src/main/res/'
const project=([x,y])=>[+(7.5*(x-560)).toFixed(2),+(7.5*(y-667)).toFixed(2)]
const shore=p.features.find(f=>f.i===4).vertices.map(i=>project(p.vertices[i].p))
const voyage=p.routes.find(r=>r.i===466)
assert.equal(voyage.group,'searoutes')
const route=voyage.points.map(project)
assert.deepEqual(voyage.points.map(a=>p.cells[a[2]].burg).filter(Boolean),[598,521])
assert(voyage.points.slice(1,-1).every(a=>p.cells[a[2]].h<20))
const path=pts=>'M'+pts.join(' ')
const visible=([x,y])=>x>=-40&&x<=840&&y>=-40&&y<=1000
const land=([x,y])=>shore.reduce((v,[a,b],i)=>{
 const [c,d]=shore[(i+1)%shore.length]
 return (b>y)!=(d>y) && x<(c-a)*(y-b)/(d-b)+a ? !v:v
},false)
let seed=46391207
const random=()=>((seed=(Math.imul(seed,1664525)+1013904223)>>>0)/4294967296)
const out=[]
const add=s=>out.push(s)
add(`<svg xmlns="http://www.w3.org/2000/svg" xmlns:xlink="http://www.w3.org/1999/xlink" width="800" height="960" viewBox="0 0 800 960" stroke-linejoin="round" stroke-linecap="round">
<defs>
<linearGradient id="sea" x2="0" y2="1"><stop stop-color="#c3d6b6"/><stop offset=".68" stop-color="#77aba4"/><stop offset="1" stop-color="#366978"/></linearGradient>
<linearGradient id="grass" x2=".25" y2="1"><stop stop-color="#82966e"/><stop offset=".6" stop-color="#d6cf91"/><stop offset="1" stop-color="#eed7a4"/></linearGradient>
<path id="coast" d="${path(shore)}Z"/><clipPath id="dry"><use xlink:href="#coast"/></clipPath>
<g id="fir" stroke="#344e3d" stroke-width="1"><path d="M0 2v-8"/><path d="M0-23L-6-11l3-1-6 9L0-5 8-2l-5-10 3 1Z" fill="#517351"/><path d="M0-21L-5-12l4-2-6 9L0-9" stroke="none" fill="#a3b471"/></g>
<g id="oak" stroke="#435a36"><path d="M0 3v-8"/><path d="M-4-3q-9 0-6-8-1-4 4-6 5-11 12-1 5 1 4 8 4 8-14 7" fill="#709054"/><path d="M-8-10q-2-6 4-6 4-9 9-1l-5 1-3 5Z" fill="#b9bc68" stroke="none"/></g>
<g id="peak" stroke="#635d49" stroke-width="1.3"><path d="M-28 0l12-15 6-13 4-2 7-15 7 16 4 3 4 10 14 16" fill="#c7af80"/><path d="M1-45l7 16 4 3 4 10L30 0 7-10l-2-7-7 2 5-11-4-3Z" fill="#787969" stroke="none"/><path d="M-11-25l5-5 7-15 7 16 5 6-9-5-4 8-4-10Z" fill="#fff3d5" stroke="none"/><path d="M-16-9l10-12m-6 14 4-6m-17 15 17-5m14-9L15-4m-5-9L21-3" fill="none" stroke-width=".85"/></g>
<g id="keep" stroke="#473c2a" stroke-width="1.4" fill="#fff0c7">
<path d="M-23 0v-20h46V0Z" fill="#d9b782"/><path d="M-26-20l8-12h34l10 12Z" fill="#924434"/>
<path d="M-9-3V-35H9V-3Z"/><path d="M-13-34L0-55l13 21Z" fill="#3b5b62"/><path d="M0-54v-14l16 4-16 5" fill="#b84329"/>
<path d="M-25 0v-24h10V0m30 0v-24h10V0"/><path d="M-28-24l8-14 8 14Zm40 0 8-14 8 14Z" fill="#a34931"/>
<path d="M-4 0v-9a4 4 0 0 1 8 0V0Zm2-23v-5h4v5Zm-18 5v5m40-5v5" fill="#493c2e"/><path d="M-31 1H31"/></g>
</defs><rect width="800" height="960" fill="url(#sea)"/>`)
for(let i=0;i<2200;i++) {
 const x=Math.round(random()*800),y=Math.round(random()*960)
 add(`<path d="M${x} ${y}q6 -2 14 0t13 0" fill="none" stroke="${i%3?'#d2e3c2':'#264b5d'}" opacity=".22"/>`)
}
for(const [w,color] of [[36,'#b5d5c0'],[26,'#87aea4'],[23,'#c2d9b9'],[12,'#558585'],[10,'#fff1c6'],[4,'#544f39']])
 add(`<use xlink:href="#coast" fill="none" stroke="${color}" stroke-width="${w}"/>`)
add('<use xlink:href="#coast" fill="url(#grass)"/><g clip-path="url(#dry)">')
const marks=[]
for(const cell of p.cells){
 const [x,y]=project(cell.p)
 if(cell.h<20||!visible([x,y])) continue
 for(let i=0;i<13;i++){
  const a=Math.round(x+random()*65-32),b=Math.round(y+random()*65-32)
  add(`<ellipse cx="${a}" cy="${b}" rx="${1+Math.floor(random()*19)}" ry="${1+Math.floor(random()*9)}" fill="${['#f7e5ad','#8e9b51','#7e8e55','#faedc6'][i%4]}" opacity=".14"/>`)
 }
 const tall=cell.h>=42
 const n=tall?1:cell.burg?0:cell.biome>=5?7:random()>.65?3:0
 for(let i=0;i<n;i++){
  const a=Math.round(x+random()*49-24),b=Math.round(y+random()*40-20)
  if(land([a,b])) marks.push([a,b,tall?'peak':cell.h>30?'fir':'oak',(tall?.86:.59)+random()*.58])
 }
}
for(const river of p.rivers) {
 const pts=river.cells.map(i=>p.cells[i]).filter(Boolean).map(c=>project(c.p))
 if(pts.some(visible))add(`<path d="${path(pts)}" stroke="#598f8c" stroke-width="4" fill="none"/>`)
}
for(const [x,y,name,size] of marks.sort((a,b)=>a[1]-b[1]))
 add(`<use xlink:href="#${name}" transform="translate(${x} ${y}) scale(${size.toFixed(2)})"/>`)
for(const r of p.routes.filter(r=>r.group!=='searoutes')){
 const pts=r.points.map(project)
 if(!pts.some(visible))continue
 for(const [w,c] of [[5,'#a38156'],[3,'#ffeab0']])add(`<path d="${path(pts)}" stroke="${c}" stroke-width="${w}" fill="none"/>`)
}
add('</g>')
for(const b of p.burgs.filter(b=>b.i)){
 const [x,y]=project([b.x,b.y])
 if(!visible([x,y])||b.i===598||b.i===521)continue
 add(`<use xlink:href="#keep" transform="translate(${x} ${y}) scale(.39)"/>`)
}
for(const [x,y] of [route[0],route.at(-1)])add(`<use xlink:href="#keep" transform="translate(${x} ${y}) scale(1.26)"/>`)
add(`<path d="${path(route)}" stroke="#f7e7bf" stroke-width="8" fill="none"/><path d="${path(route)}" stroke="#974534" stroke-width="5" stroke-dasharray="8 12" fill="none"/>
<g transform="translate(672 812)" stroke="#f6e8ba" fill="none"><circle r="55"/><circle r="48"/>`)
for(let n=0;n<8;n++)add(`<g transform="rotate(${45*n}) scale(${n%2?.57:1})"><path d="M0-69L-11 0H11Z" fill="#234653"/><path d="M0-69L-11 0H0Z" fill="#f8e0a0"/></g>`)
add(`<circle r="6" fill="#ae5535"/><text text-anchor="middle" y="-79" font-family="serif" font-size="22" fill="#fff0ca">N</text></g>
<text x="302" y="824" fill="#f9e8bd" font-size="32" font-family="serif" font-style="italic" letter-spacing="4" text-anchor="middle">The Heron Reach</text>
<path d="M135 849h148m38 0h148M292 849l10-5 10 5-10 5Z" fill="#ffedc6" stroke="#ffedc6"/>
<rect x="8" y="8" width="784" height="944" fill="none" stroke="#f2e1ac" stroke-width="3"/><rect x="14" y="14" width="772" height="932" fill="none" stroke="#705735"/>
</svg>`)
const svg='art/heron-reach/chart.svg'
writeFileSync(svg,out.join('\n'))
writeFileSync(res+'raw/heron_reach.json',JSON.stringify({seed:info.seed,routeId:voyage.i,route})+'\n')
const png=execFileSync('rsvg-convert',['-w','1600',svg],{maxBuffer:16e6})
execFileSync('magick',['png:-','-quality','94',res+'drawable-nodpi/heron_reach_chart.webp'],{input:png})
