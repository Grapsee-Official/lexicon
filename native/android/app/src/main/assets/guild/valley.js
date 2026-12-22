// The Alder road. Metres, Y up, camera moving towards negative Z.
// Static coloured geometry is batched per set. No network, textures or models.
(function () {
'use strict';
const T = THREE, pi = Math.PI, sin = Math.sin, cos = Math.cos;
const renderer = new T.WebGLRenderer({antialias:true, alpha:false, powerPreference:'low-power'});
// Old Android WebViews can present a blank hardware canvas inside a Compose layer.
const compat=/Chrome\/(?:[5-7]\d|8[0-5])\./.test(navigator.userAgent);
const screen = compat?document.createElement('img'):renderer.domElement;
document.body.appendChild(screen);
const camera = new T.PerspectiveCamera(55,1,.05,205);
let seed = 9142;
function random(){ seed = (Math.imul(1664525,seed)+1013904223)>>>0; return seed/4294967296 }
function pick(a){ return a[Math.floor(random()*a.length)] }
const boxGeo = new T.BoxGeometry().toNonIndexed(), rockGeo = new T.IcosahedronGeometry(1,0);
const ballGeo = new T.IcosahedronGeometry(1,1), postGeo = new T.CylinderGeometry(1,1,1,10).toNonIndexed();
const peakGeo = new T.ConeGeometry(1,1,8).toNonIndexed();
const matrix = new T.Matrix4(), vector = new T.Vector3(), normal = new T.Vector3();
const sun = new T.Vector3(-.57,.81,.36).normalize();
let positions=[], colours=[], scene;
function start(fog,near,far){
    scene = new T.Scene();
    scene.background=new T.Color(fog);
    scene.fog = new T.Fog(fog,near,far);
    return scene;
}
function batch(parent=scene){
    const geo = new T.BufferGeometry();
    geo.setAttribute('position', new T.Float32BufferAttribute(positions,3));
    geo.setAttribute('color', new T.Float32BufferAttribute(colours,3));
    const mesh = new T.Mesh(geo,new T.MeshBasicMaterial({vertexColors:true,side:T.DoubleSide}));
    parent.add(mesh);
    positions=[]; colours=[];
    return mesh;
}
function vertex(x,y,z,c,l){
    positions.push(x,y,z);
    colours.push((c>>16&255)*l/255,(c>>8&255)*l/255,(c&255)*l/255);
}
function form(g,x,y,z,w,h,d,c,rz=0,ry=0,rx=0,lit=true){
    matrix.makeRotationFromEuler(new T.Euler(rx,ry,rz));
    const pts=g.attributes.position, ns=g.attributes.normal;
    let light=1;
    for(let i=0;i<pts.count;i++){
        if(lit && i%3===0){
            normal.fromBufferAttribute(ns,i).set(normal.x/w,normal.y/h,normal.z/d).transformDirection(matrix);
            light=.71+.12*normal.y+.31*Math.max(0,normal.dot(sun));
        }
        vector.fromBufferAttribute(pts,i);
        vector.set(vector.x*w,vector.y*h,vector.z*d).applyMatrix4(matrix);
        vertex(x+vector.x,y+vector.y,z+vector.z,c,light);
    }
}
const box=(...args)=>form(boxGeo,...args), ball=(...args)=>form(ballGeo,...args),
    rock=(...args)=>form(rockGeo,...args), post=(...args)=>form(postGeo,...args),
    cone=(...args)=>form(peakGeo,...args);
function quad(a,b,c,d,color,light=1){
    for(const v of [a,b,c,c,d,a])vertex(v[0],v[1],v[2],color,light);
}
function beam(x,y,X,Y,z,w,d,c){
    box((x+X)/2,(y+Y)/2,z,Math.hypot(X-x,Y-y),w,d,c,Math.atan2(Y-y,X-x));
}
const glowMap = (function(){
    const cv=document.createElement('canvas');cv.width=cv.height=64;
    const ctx=cv.getContext('2d'), gradient=ctx.createRadialGradient(32,32,0,32,32,32);
    gradient.addColorStop(0,'#fffdeb');gradient.addColorStop(.16,'rgba(255,196,97,.52)');
    gradient.addColorStop(.5,'rgba(255,162,49,.14)');gradient.addColorStop(1,'rgba(255,151,50,0)');
    ctx.fillStyle=gradient;ctx.fillRect(0,0,64,64);
    return new T.CanvasTexture(cv);
})();
function glow(x,y,z,r,opacity){
    const s=new T.Sprite(new T.SpriteMaterial({map:glowMap,transparent:true,opacity,
        depthWrite:false,blending:T.AdditiveBlending}));
    s.position.set(x,y,z);s.scale.set(r,r,1);scene.add(s);return s;
}
const outside=start(0xffedd1,12,76);
const sky=new T.Mesh(new T.SphereGeometry(150,36,24), new T.ShaderMaterial({
    side:T.BackSide,depthWrite:false,uniforms:{time:{value:0}},
    vertexShader:`varying vec3 v;
    void main(){v=position;gl_Position=projectionMatrix*modelViewMatrix*vec4(position,1.);}`,
    fragmentShader:`varying vec3 v;uniform float time;
    float h(vec2 p){return fract(sin(dot(p,vec2(41.31,289.1)))*43758.54);}
    float n(vec2 p){vec2 f=fract(p);p=floor(p);f=f*f*(3.-2.*f);
      return mix(mix(h(p),h(p+vec2(1,0)),f.x),mix(h(p+vec2(0,1)),h(p+1.),f.x),f.y);}
    void main(){
      vec3 d=normalize(v);float y=max(.015,d.y);
      vec2 q=d.xz*1.38/(y+.13)+vec2(time*.018,0.);
      float a=n(q)*.55+n(q*2.1)*.26+n(q*4.5)*.13+n(q*10.)*.06;
      vec3 c=mix(vec3(1.,.91,.77),vec3(.28,.62,.84),smoothstep(.01,.47,y));
      c=mix(c,mix(vec3(.86,.83,.81),vec3(1.,.99,.91),smoothstep(.5,.69,a)),smoothstep(.49,.6,a));
      float light=length(d-vec3(-.135,.29,-.945));
      gl_FragColor=vec4(c+vec3(1.,.74,.38)*(.4*exp(-light*7.)+.7*exp(-light*90.)),1.);
    }`
}));
outside.add(sky);
const wood=0x673f2b, oak=0x986541, trim=0x482f28, gold=0xe0ae55, ivory=0xffe7b3;
function windowPane(x,y,z,w,h){
    box(x,y,z,w+.12,h+.12,.09,trim);
    box(x,y,z+.05,w,h,.04,0xffcb71,0,0,0,false);
    box(x,y,z+.08,.045,h,.04,wood);
    box(x,y+.1,z+.09,w,.045,.04,wood);
    box(x,y-h/2-.08,z+.04,w+.3,.09,.23,oak);
}
function house(x,z,s,hall){
    const w=2.8*s, e=3.5*s, ridge=e+2.85*s;
    box(x,e/2-.1,z-2*s,w*2,e+.2,4*s,0xffe7be);
    quad([x-w,e,z],[x,ridge,z],[x+w,e,z],[x+w,e,z],0xf1d29c);
    for(let j=0;j<3;j++)box(x,(.13+j*1.66)*s,z+.04,2*w+.1,.16*s,.15,wood);
    for(let j=-2;j<=2;j++)box(x+j*1.36*s,e/2,z+.08,.14*s,e,.18,wood);
    for(const k of [-1,1]){
        box(x+k*w*.52,(ridge+e)/2,z-1.93*s,4.6*s,.24*s,4.7*s,hall?0x4f666d:0xab5540,-k*.79);
        beam(x,e+3*s,x+k*3.16*s,e-.26*s,z+.45*s,.19*s,.2*s,wood);
        beam(x+k*.08*s,e,x+k*1.36*s,e+1.42*s,z+.08,.12*s,.1,wood);
        beam(x+k*1.4*s,1.82*s,x+k*2.7*s,e,z+.1,.12*s,.12,wood);
        box(x+k*1.4*s,e+.68*s,z+.04,.13*s,1.34*s,.12,wood);
        windowPane(x+k*1.95*s,1.02*s,z+.1,.66*s,.83*s);
        windowPane(x+k*.69*s,2.61*s,z+.11,.63*s,1.02*s);
        if(hall){
            for(let j=0;j<17;j++)box(x+k*(j+.5)*.179*s,ridge+.136*s-(j+.5)*.18*s,z-2*s,.26*s,.04*s,4.68*s,0x526871,-k*.79);
            box(x+k*1.17*s,1.3*s,z+.4,.19,.36,.19,0xffdf8a,0,0,0,false);
            cone(x+k*1.17*s,1.3*s+.26,z+.4,.22,.2,.22,trim);
            glow(x+k*1.17*s,1.3*s,z+.59,2,.85);
        }
    }
    box(x+1.87*s,4.9*s,z-2*s,.54*s,2.2*s,.6*s,0x9c674f);
    box(x+1.87*s,6*s,z-2*s,.7*s,.22*s,.74*s,wood);
    box(x,1.02*s,z+.12,1.56*s,2.04*s,.25,trim);
    for(let i=-3;i<=3;i++)box(x+i*.182*s,.95*s,z+.26,.172*s,1.91*s,.06,oak);
    for(const y of [.38,1.52])box(x,y*s,z+.31,1.3*s,.09*s,.06,trim);
    ball(x+.42*s,.91*s,z+.39,.067*s,.067*s,.067*s,gold);
    box(x,e+.83*s,z+.14,1.13*s,1.13*s,.14,0x274e4b,pi/4);
    box(x,e+.83*s,z+.24,.76*s,.76*s,.07,gold,pi/4);
    box(x,e+.83*s,z+.29,.58*s,.58*s,.05,0x274e4b,pi/4);
    box(x,e+.83*s,z+.34,.14*s,.57*s,.03,ivory,.35);
    if(hall){
        for(const k of [-1,1]){
            box(x+k*2.16*s,2.55*s,z+.23,.75*s,1.56*s,.06,0x236065);
            box(x+k*2.16*s,2.54*s,z+.28,.39*s,.39*s,.03,gold,pi/4);
            box(x+k*2.16*s,2.54*s,z+.32,.29*s,.29*s,.03,0x236065,pi/4);
        }
        box(x,6.65*s,z-2*s,1*s,1.35*s,1*s,0xe2c297);
        windowPane(x,6.71*s,z-1.5*s,.48*s,.86*s);
        cone(x,8.14*s,z-2*s,1*s,2.24*s,1*s,0x46626b);
        post(x,9.45*s,z-2*s,.035,.9,.035,wood);
        ball(x,9.91*s,z-2*s,.1,.1,.1,gold);
    }
}
function tree(x,z,h,tint){
    const y=ground(x,z);
    post(x,y+h*.38,z,h*.049,h*.8,h*.049,wood,.065*sin(x));
    for(let i=-2;i<=2;i++)beam(x,y+h*.31,x+i*h*.115,y+h*.75,z,h*.05,h*.052,wood);
    for(let i=0;i<42;i++){
        const a=i*2.4,r=Math.sqrt(random())*.34*h;
        const size=h*(.10+random()*.105);
        rock(x+cos(a)*r,y+h*(.67+.28*random())-r*.27,z+sin(a)*r,size,size*.95,size,
            tint?pick([0xdf9445,0xb96b39,0xe9b94e]):pick([0x84a650,0x667f38,0x4d733e,0xb2bb54,0x789443]),a);
    }
}
function path(z){return 1.28*sin(z*.235)}
function ground(x,z){return Math.min(1,Math.max(0,(Math.abs(x-path(z))-1.9)*.17))*(.55+.62*sin(z*.25)+.42*cos(x*.38))}
for(let i=-18;i<=18;i++){
    const x=i*2.8,z=-37+random()*10,h=8+random()*13;
    cone(x,h*.44,z,9,h*1.2,9,0x7e94ac,random()*.3);
    cone(x,h*.91,z,2.7,h*.31,2.7,0xe4e5df);
    rock(x,0,-18,12,3+random()*4,12,0x86a469);
}
batch();
for(let z=-14;z<44;z++){
    for(let x=-28;x<28;x++){
        const v=(i,j)=>[i,ground(i,j)-.035,j];
        quad(v(x,z),v(x+1,z),v(x+1,z+1),v(x,z+1),0x9eaf54,.87+.085*sin(x*.4+z*.55)+random()*.065);
    }
    const edge=(i,k)=>[path(i)+k*(1.85+.08*sin(5*i)),0,i];
    quad(edge(z,-1),edge(z,1),edge(z+1,1),edge(z+1,-1),0xe6c393,.96+.033*random());
    for(let j=0;j<17;j++){
        const x=path(z)+(random()-.5)*3.97;
        rock(x,.007,z+random(),.06+.18*random(),.008,.065+random()*.08,pick([0xe8c9a2,0xffe4b4,0xd5ac78]));
    }
}
// Paint the shadow of the canopy in world space so pools of sunlight remain on
// the same cobbles as the camera moves. Two scales of noise break up the edges.
const lane=batch();
lane.material.onBeforeCompile=shader=>{
    shader.vertexShader='varying vec2 groundXZ;\n'+shader.vertexShader.replace('#include <begin_vertex>',
        '#include <begin_vertex>\ngroundXZ=position.xz;');
    shader.fragmentShader='varying vec2 groundXZ;\n'+shader.fragmentShader.replace('void main() {',
        `float grain(vec2 p){vec3 a=fract(p.xyx*.1031);a+=dot(a,a.yzx+33.33);return fract((a.x+a.y)*a.z);}
        float wash(vec2 p){
          vec2 f=fract(p); p=floor(p); f=f*f*(3.-2.*f);
          return mix(mix(grain(p),grain(p+vec2(1.,0.)),f.x),mix(grain(p+vec2(0.,1.)),grain(p+1.),f.x),f.y);
        }
        void main() {`).replace('#include <color_fragment>',`
        #include <color_fragment>
        vec2 g=groundXZ;
        float shade=.58*wash(g*vec2(.5,.82))+.25*wash(g*3.)+.17*wash(g*9.);
        float bank=smoothstep(1.25,1.88,abs(g.x-1.28*sin(g.y*.235)));
        diffuseColor.rgb*=mix(vec3(1.04,1.026,1.),vec3(.59,.65,.74),
          clamp(smoothstep(.5,.65,shade)+bank*.43,0.,1.));
        diffuseColor.rgb+=.047*(grain(floor(g*74.))-.5);`);
};
house(0,0,1.22,true);
house(-6.9,2.9,1.07,false);house(7,4,.99,false);
for(let i=0;i<18;i++)house((i%2?1:-1)*(5+random()*18),-4-random()*10,.64+random()*.45,false);
for(let i=0;i<47;i++)tree((i%2?1:-1)*(6+random()*14),-10+random()*46,4+random()*6,i%6===0);
for(const k of [-1,1]){
    for(let i=0;i<7;i++)tree(k*(3.95+random()*1.2),5+i*5.8,4+random()*3,i%4===1);
    for(let z=5;z<35;z+=2){
        let x=path(z)+k*2.74,dx=path(z+2)-path(z);
        box(x,.48,z,.135,1.14,.135,wood);
        for(const y of [.38,.87])box(x+dx/2,y,z+1,.09,.13,Math.hypot(dx,2),oak,0,Math.atan2(dx,2));
    }
}
// Split the roadside into short sections so the camera can cull them as it passes.
batch();
for(let i=0;i<3200;i++){
    if(i && i%400===0)batch();
    const z=(Math.floor(i/400)+random())*4.6,x=path(z)+(random()<.5?1:-1)*(1.73+Math.pow(random(),1.5)*5),y=ground(x,z);
    const r=.05+.22*random();
    rock(x,y+.03,z,r,r*.79,r,pick([0xb4ba4c,0x739338,0x789443,0x4a783e,0xc5c85b]));
    if(i%3===0){
        const c=pick([0xfaeee0,0xffca3c,0xfff1d0,0xef8052,0x919be1]);
        for(let j=0;j<3;j++)rock(x+random()*.16,y+r+.04+random()*.13,z+random()*.1,.051,.043,.046,c);
    }
}
batch();
// Flexible blades anchored to uneven terrain.
for(let i=0;i<15500;i++){
    const z=random()*35,x=path(z)+(i%2?1:-1)*(1.68+random()*3.7),y=ground(x,z);
    const h=.075+random()*.32;
    vertex(x-.022,y,z,0x617f33,1);vertex(x+.022,y,z,0x617f33,1);
    vertex(x+random()*.18-.06,y+h,z,0xd4dc61,1);
}
const field=batch();
field.material.onBeforeCompile=function(shader){
    shader.uniforms.t=sky.material.uniforms.time;
    shader.vertexShader='uniform float t;\n'+shader.vertexShader.replace('#include <begin_vertex>',
        'vec3 transformed=position;transformed.x+=max(0.,color.r-.42)*.19*sin(position.z*1.9+position.x*1.3+t*2.);');
};
const shadow=new T.Mesh(new T.CircleGeometry(1,30),new T.MeshBasicMaterial({color:0x593927,transparent:true,opacity:.31,depthWrite:false}));
shadow.rotation.x=-pi/2;shadow.scale.set(.46,.21,1);outside.add(shadow);
const birds=[];
for(let i=0;i<8;i++){
    for(const k of [-1,1])beam(0,0,k*.31,.1,0,.04,.12,trim);
    birds.push(batch());
}
const hall=start(0xffd49c,5,19);
box(0,0,0,12,.08,14,0x936046);
box(0,3,-4,12,6,.3,0xa57554);
for(let j=-5;j<=5;j++){
    box(j,3,-3.77,.17,6,.23,trim);
    box(0,5.7,j,12,.3,.23,trim);
}
for(let j=0;j<7;j++)box(0,j*.96,-3.79,12,.12,.24,wood);
for(const k of [-1,1]){
    box(k*4,3,0,.1,6,10,oak);
    for(let j=-3;j<5;j+=2){
        box(k*3.42,2.4,j,.37,5,.39,trim);
        beam(k*3.42,2.52,k*.85,5.6,j,.3,.35,wood);
        beam(k*3.42,3.2,k*1.5,5.6,j,.085,.4,oak);
    }
    for(let j=0;j<2;j++){
        const x=k*(.69+1.32*j);
        windowPane(x,3.46,-3.65,1.04,3.5);
        for(let m=-3;m<=3;m++)box(x,3.42+m*.45,-3.54,1.02,.046,.06,wood);
        glow(x,3.52,-3.32,4.8,.66);
    }
    box(k*1.83,1.83,-.7,1.58,1.38,.16,trim);
    box(k*1.83,1.83,-.59,1.47,1.27,.06,oak);
    for(let j=0;j<9;j++){
        const x=k*1.83+(j%3-1)*.45,y=1.83+(Math.floor(j/3)-1)*.385;
        box(x,y,-.54,.34,.34,.018,pick([0xfbdca1,ivory,0xe9cb90]),random()*.25-.1);
        for(let m=0;m<3;m++)box(x,y+m*.047-.036,-.52,.13+random()*.15,.012,.02,oak);
        rock(x,y+.14,-.51,.034,.034,.03,0x8f3524);
    }
    const x=k*.84;
    post(x,3.67,.48,.015,2.28,.015,trim);
    cone(x,2.59,.48,.207,.2,.207,wood);
    post(x,2.33,.48,.131,.33,.131,0xffe29a,0,0,0,false);
    post(x,2.15,.48,.17,.07,.17,wood);
    for(let i=0;i<6;i++)post(x+.134*cos(i*pi/3),2.33,.48+.134*sin(i*pi/3),.012,.34,.012,trim);
    glow(x,2.36,.65,1.52,.8);
}
for(let j=0;j<15;j++)box(0,1.03,1.7+j*.082,5,.105,.081,pick([0xb2784d,0xb97f52,0xc58759]));
box(0,.49,2.46,4.8,1,.68,wood);
for(let j=-6;j<=6;j++)box(j*.34,.48,2.82,.28,.94,.04,oak);
box(0,.92,2.85,5,.08,.08,gold);
for(let j=0;j<3;j++)box(-.63,1.14+j*.11,2.18,.51,.097,.42,[wood,0x345051,0x8e4836][j],0,j*.14);
for(const k of [-1,1])box(k*.224,1.135,2.43,.445,.072,.49,ivory,-k*.08);
post(.49,1.156,2.37,.077,.14,.077,0x25303a);
beam(.49,1.19,.69,1.59,2.37,.014,.016,gold);
ball(.665,1.56,2.37,.052,.194,.018,ivory,-.54);
post(-.73,1.61,2.19,.048,.31,.048,ivory);
ball(-.73,1.81,2.19,.025,.066,.025,0xffec94);
const flame=glow(-.73,1.82,2.23,.84,.86);
batch();
const coats=[0x1d635c,0x9a3930,0x344565], hair=0x4c2c25;
function person(cloth,pin,clerk){
    const body=new T.Group(), legs=[];
    const skin=0xf5bd90, coat=clerk?0x365c4b:coats[cloth];
    for(const k of [-1,1]){
        post(0,-.28,0,.079,.57,.085,0x393549);
        post(0,-.52,0,.091,.29,.092,wood);
        ball(0,-.67,.04,.092,.065,.159,trim);
        const leg=batch(body);leg.position.set(k*.106,.738,0);legs.push(leg);
    }
    for(const k of [-1,1]){
        ball(k*.237,1.04,.035,.091,.304,.113,ivory,k*.16);
        ball(k*.276,.839,.06,.079,.085,.091,skin);
    }
    ball(0,1.038,0,.239,.373,.171,coat);
    cone(0,.88,0,.302,.649,.241,coat);
    post(0,.957,0,.224,.073,.177,wood);
    box(0,.955,.177,.105,.069,.018,gold);
    post(0,1.34,0,.089,.16,.089,skin);
    ball(0,1.565,-.059,.239,.263,.211,hair);
    if(clerk)ball(0,1.592,-.262,.161,.173,.162,hair);
    ball(0,1.528,.03,.208,.227,.187,skin);
    for(const k of [-1,1]){
        ball(k*.083,1.525,.201,.028,.042,.013,trim);
        ball(k*.083,1.51,.21,.017,.016,.009,0x7c5738);
        ball(k*.09,1.545,.216,.008,.008,.006,ivory);
        beam(k*.051,1.59,k*.121,1.587,.2,.01,.008,hair);
        ball(k*.195,1.525,.096,.043,.181,.06,hair,k*.08);
        ball(k*.094,1.704,.112,.144,.088,.095,hair,k*-.44);
        beam(0,1.44,k*.029,1.451,.206,.008,.007,0x9c5946);
        beam(k*.126,1.31,0,1.168,.16,.071,.039,ivory);
    }
    if(clerk){
        for(let i=0;i<7;i++)ball(-.19+.012*sin(i*3),1.44-i*.061,.158,.046,.056,.056,hair);
        ball(-.19,1.041,.16,.045,.04,.055,gold);
    }else{
        cone(0,.997,-.105,.375,.95,.235,coat);
        post(0,1.304,0,.251,.125,.205,0xc97b34);
        box(-.175,1.052,-.257,.097,.49,.028,0xe1a542,-.25);
        box(.025,.936,-.298,.38,.306,.16,wood);
        box(.025,.996,-.388,.395,.14,.043,oak);
        box(.025,.934,-.42,.046,.082,.015,gold);
        if(pin===1){
            post(0,1.79,0,.348,.045,.334,0xb57838);
            cone(0,1.946,0,.271,.32,.25,0xdaa552);
        }
        if(pin===2){
            post(.344,.87,.153,.021,1.74,.021,wood);
            rock(.344,1.79,.153,.074,.14,.074,0x7ed4db);
        }
    }
    ball(0,1.198,.204,.044,.044,.027,gold);
    batch(body);body.userData.legs=legs;return body;
}
const clerk=person(0,0,true);clerk.position.set(0,0,1.52);clerk.scale.setScalar(1.22);hall.add(clerk);
const motes=new T.BufferGeometry(), dust=[];
for(let i=0;i<210;i++)dust.push(random()*5-2.5,random()*4,random()*4-1);
motes.setAttribute('position',new T.Float32BufferAttribute(dust,3));
const sparks=new T.Points(motes,new T.PointsMaterial({color:0xffe0a4,size:.017,opacity:.68,transparent:true}));
hall.add(sparks);
let traveller, outfit=-1,mode=-1,started=0,still=false,quality=compat?1:Math.min(devicePixelRatio,1.6),previous=0,frame=0;
function resize(){
    camera.aspect=innerWidth/innerHeight;camera.updateProjectionMatrix();
    renderer.setPixelRatio(quality);renderer.setSize(innerWidth,innerHeight,false);
    if(compat) {
        screen.width=renderer.domElement.width;screen.height=renderer.domElement.height;
        screen.style.width=innerWidth+'px';screen.style.height=innerHeight+'px';
    }
    if(still && traveller)render(performance.now());
}
function render(now){
    const t=still?2:now*.001;
    // Leave the lower third for the native invitation and clothing controls.
    const shift=mode===2?.098:mode===1?0:.029;
    camera.setViewOffset(innerWidth,innerHeight,0,innerHeight*shift,innerWidth,innerHeight);
    const phase=still||mode===3?1:Math.min(1,(now-started)/(mode===0?7600:1800));
    const p=phase*phase*(3-2*phase);
    if(mode===1){
        camera.position.set(.23*(1-p),1.97,7.0-1.77*p);
        camera.lookAt(0,1.06,1.54);flame.material.opacity=.85+.09*sin(t*7);
        clerk.rotation.y=.09*sin(t*1.6);clerk.position.y=.006*sin(t*2.5);
        sparks.position.y=.2*sin(t*.59);sparks.rotation.y=t*.048;
        renderer.render(hall,camera);
    }else{
        const intro=mode!==2, z=intro?40-17*p:21;
        const ahead=intro?7.1:6.3;
        // Frame the walker against the entrance throughout the bend.
        const cx=intro?path(z-ahead)*1.19:1.05;
        camera.position.set(cx,intro?3.55-1.67*p:1.76,z);
        camera.lookAt(0,intro?.52:-.05,0);
        sky.position.copy(camera.position); sky.material.uniforms.time.value=t;
        const step=intro?sin((40-z)*3.18)*(1-Math.pow(p,12)):0;
        traveller.position.set(cx*(1-ahead/z)-(intro?.16:0),.014+.037*step*step,z-ahead);
        shadow.position.set(traveller.position.x+.12,.027,z-ahead);
        traveller.rotation.y=intro?pi+.28*cos((z-ahead)*.235):.31*sin(t*.63);
        traveller.userData.legs.forEach((v,i)=>v.rotation.x=step*(i?1:-1)*.44);
        birds.forEach((b,i)=>{
            b.position.set(12-((t*1.22+i*1.03)%25),10+sin(i*.67)+.32*sin(t+i),-10-i);
            b.rotation.y=.2*sin(t+i);b.rotation.z=.2*sin(t*3+i);
        });
        renderer.render(outside,camera);
    }
    if(compat)screen.src=renderer.domElement.toDataURL('image/jpeg',.9);
    if(!still)frame=requestAnimationFrame(animate);
}
function animate(now){
    if(now-previous<(compat?54:31)){frame=requestAnimationFrame(animate);return}
    if(now-previous>59 && now-previous<350 && quality>.8){quality=Math.max(.8,quality-.065);resize()}
    previous=now;render(now);
}
window.direct=function(next,cloth,pin,reduced){
    if(mode!==next && !(mode===0 && next===3))started=performance.now();
    mode=next;still=reduced;
    if(outfit!==cloth*3+pin){
        if(traveller){
            outside.remove(traveller);
            traveller.traverse(v=>{if(v.isMesh){v.geometry.dispose();v.material.dispose()}});
        }
        traveller=person(cloth,pin,false);outside.add(traveller);outfit=cloth*3+pin;
    }
    cancelAnimationFrame(frame);render(performance.now());
};
addEventListener('resize',resize);resize();
})();
