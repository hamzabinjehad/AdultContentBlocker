// Exposure sheet compositor for Five Minutes. RGB24 stream, 1280 x 720, 24 fps.
#include <algorithm>
#include <array>
#include <cmath>
#include <cstdio>
#include <fstream>
#include <iostream>
#include <map>
#include <string>
#include <vector>
#include <utility>
#include <stdexcept>
using namespace std;
using pixels=vector<unsigned char>;
constexpr int W=1280,H=720;
constexpr float tau=6.283185307f;
pixels canvas(3*W*H,0);
map<string,pixels> sources;
pixels readfile(string name, bool optional=false){
    ifstream f(name,ios::binary|ios::ate);
    if(!f){if(optional)return {};throw runtime_error(name);}
    pixels v(f.tellg());
    f.seekg(0);
    f.read((char*)v.data(),v.size());
    return v;
}
const pixels& plate(string name){
    auto &p=sources[name]; if(p.empty()) p=readfile(name+".rgb");
    return p;
}
inline float sat(float x){return min(1.0f,max(0.0f,x));}
inline float smooth(float u){u=sat(u);return u*u*(3.f-2.f*u);}
float mix(float a,float b,float w){return a+(b-a)*w;}
float fract(float x){return x-floorf(x);}
float randomN(int i){unsigned k=i*747796405u+2891336453u;k=((k>>((k>>28u)+4u))^k)*277803737u;return ((k>>22u)^k)*2.3283064e-10f;}
inline unsigned char bytec(float x){return (unsigned char)min(255.f,max(0.f,x+.5f));}
inline void blend(int x,int y,float a,float r,float g,float b){
    if(x<0||x>=W||y<0||y>=H||a<=0)return;
    auto d=&canvas[(y*W+x)*3];
    d[0]=bytec(mix(d[0],r,a)); d[1]=bytec(mix(d[1],g,a)); d[2]=bytec(mix(d[2],b,a));
}
void gleam(float x,float y,float rx,float ry,float amp,float r=255,float g=170,float b=66){
    for(int j=max(0,int(y-ry));j<=min(H-1,int(y+ry));j++){
        float dy=(j-y)/ry;
        for(int i=max(0,int(x-rx));i<=min(W-1,int(x+rx));i++){
            float dx=(i-x)/rx; float f=1-dx*dx-dy*dy;
            if(f<=0)continue;
            auto p=&canvas[(j*W+i)*3]; f*=f*amp;
            p[0]=bytec(p[0]+r*f); p[1]=bytec(p[1]+g*f); p[2]=bytec(p[2]+b*f);
        }
    }
}
void glint(float x,float y,float q){
    gleam(x,y,37,35,.23f*q);
    gleam(x,y,13,13,.83f*q);
    gleam(x,y,6,6,q,255,255,230);
    gleam(x,y,52,1.8f,.42f*q); gleam(x,y,1.8f,27,.56f*q);
}
// Bilinear sampling uses 8-bit fractions and a separate camera for each sheet.
void shoot(const pixels &src,int w,int h,float scale,float cx,float cy,float light,float side){
    int xs[W],bits[W];
    for(int x=0;x<W;x++){
        float u=clamp((x-W*.5f)*scale+cx,0.f,w-1.001f);
        xs[x]=3*int(u); bits[x]=int(256*(u-int(u)));
    }
    for(int y=0;y<H;y++){
        float v=clamp((y-H*.5f)*scale+cy,0.f,h-1.001f);
        auto row=src.data()+int(v)*w*3;
        auto out=canvas.data()+y*W*3;
        int b=int(256*(v-int(v)));
        for(int x=0;x<W;x++){
            int a=bits[x]; auto lo=row+xs[x];auto hi=lo+w*3;
            float l=light*(1-side*sat((x-762)/352.f)*sat((310-y)/135.f));
            for(int c=0;c<3;c++){
                int top=lo[c]*(256-a)+lo[c+3]*a;
                int bot=hi[c]*(256-a)+hi[c+3]*a;
                *out++=bytec((top*(256-b)+bot*b)*(l/65536));
            }
        }
    }
}
void logo(const pixels&mark,int cx,int cy,float opacity){
    for(int y=0;y<90;y++)for(int x=0;x<90;x++){
        auto p=&mark[(y*90+x)*4];
        blend(cx-45+x,cy-45+y,p[3]*(opacity/255),p[0],p[1],p[2]);
    }
}
void type(const pixels &layer,float alpha,int reveal,bool hideEnglish){
    if(layer.empty()||alpha<=0)return;
    for(int y=0;y<H;y++){
        if(hideEnglish && y>500)break; auto p=&layer[y*W*4]; auto out=&canvas[y*W*3];
        for(int x=0;x<W;x++,p+=4,out+=3){
            if(!p[3]) continue; if(x>reveal&&x<907&&y>=521&&y<=585){blend(x,y,.96f,10,17,30);continue;}
            float a=p[3]*(alpha/255.f);
            for(int c=0;c<3;c++)out[c]=bytec(mix(out[c],p[c],a));
        }
    }
}
void vignette(float fade,bool line){
    static vector<float> mask;
    if(mask.empty()){
        for(int y=0;y<H;y++)for(int x=0;x<W;x++){
            float a=(x-640)/800.f,b=(y-360)/490.f;
            mask.push_back(1-.128f*(a*a+b*b)*(a*a+b*b));
        }
    }
    for(int y=0;y<H;y++){
        float row=fade*(line?1-.62f*smooth((y-438)/245.f):1.f);
        auto p=&canvas[y*W*3];
        for(int x=0;x<W;x++,p+=3){
            float v=mask[y*W+x]*row;
            for(int c=0;c<3;c++)p[c]=(unsigned char)(p[c]*v+.5f);
        }
    }
}
void runner(int f,float u){
    const auto& cel=plate("run");
    int k=(f/2)%8;
    int x0[]={32,467,857,1222,32,465,860,1220};
    int x1[]={389,740,1170,1669,390,739,1174,1668};
    int hip[]={185,620,1040,1440,184,617,1040,1437};
    int y0=k<4?0:470;
    float x= mix(-147,1435,u),y=643;
    for(int j=-12;j<13;j++)for(int i=-126;i<127;i++){
        float a=sat(1.f-i*i/15876.f-j*j/144.f);
        blend(x+i,y+j,.48f*a,14,16,39);
    }
    for(int j=0;j<263;j++){
        for(int i=-143;i<143;i++){
            int sx=hip[k]+int(i*1.7857f);
            if(sx<x0[k]||sx>=x1[k])continue;
            const auto p=&cel[(1672*(y0+int(j*1.7857f))+sx)*3];
            float g=p[1]-max(p[0],p[2]);
            float a=sat(1.f-(g-10)/106);
            if(a>0) blend(roundf(x)+i,y+j-248,a,p[0],p[1]-max(0.f,g-3.f),p[2]);
        }
    }
}
using point=pair<float,float>;
const vector<point> road={{253,159},{286,160},{360,195},{450,204},{530,201},{600,201},{625,190},{607,174},{526,154},{545,140},{625,125}};
const vector<point> ring={{285,113},{425,60},{507,75},{623,122},{675,173},{665,204},{560,262},{475,350},{370,389},{269,344},{107,247},{97,193},{154,157},{235,126},{285,113}};
point travel(const vector<point>&path,float norm){
    float len=0;
    for(int i=1;i<path.size();i++)len+=hypotf(path[i].first-path[i-1].first,path[i].second-path[i-1].second);
    float pos=norm*len;
    for(int i=1;i<path.size();i++){
        auto [x,y]=path[i-1];auto [xp,yp]=path[i]; float d=hypotf(xp-x,yp-y);
        if(pos<=d)return {mix(x,xp,pos/d),mix(y,yp,pos/d)};
        pos-=d;
    }
    return path.back();
}

// Rain on glass, lit dust, snow and separated drifting petals.
void atmosphere(int id,float t){
    bool rain=id==10,petals=id>=46&&id<=49,snow=id==6||id==9||id==41||id==42||id==45;
    bool dust=(id>=21&&id<=28)||(id>=36&&id<=40)||id==7||id==5||id==8;
    if(!(rain||petals||snow||dust))return;
    if(rain){
        for(int i=0;i<190;i++){
            int b=i*8;float x=1279*randomN(b+1),y=808*fract(randomN(b+2)+t*(.09+.22*randomN(b+3)));
            if((x<555&&x>135)||(x<747&&y>306&&x>92))continue;
            float strength=.09f+.25f*randomN(b+4);
            for(int j=0;j<20;j++)blend(x+.036f*j,y-j,(20-j)*strength/20,158,213,255);
            gleam(x,y,1.9f,3.8f,strength,117,166,224);
        }
        return;
    }
    int n=petals?31:(snow?140:46);
    for(int i=0;i<n;i++){
        int b=135*i+id*325;
        float z=randomN(b+1);
        float speed=(petals?.066f:(snow?.071f:-.023f))*(.5f+.9f*z);
        float y=793*fract(randomN(b+2)+speed*t)-28;
        float x=1380*fract(randomN(b+3)+t*(petals?.048f:.011f)*(.3f+z))-50+sin(t*1.1f+randomN(b+4)*tau)*(petals?48:13);
        float g=.48f+.48f*sinf(randomN(b+5)*tau+t*1.85f);
        if(petals){
            float phi=t*(.35f+z)+i*.61f,cs=cosf(phi),sn=sinf(phi);
            float a=3.1f+z*9.f,bb=a*(.17f+g*.3f);
            for(int j=-13;j<=13;j++)for(int k=-13;k<=13;k++){
                float xx=(cs*j-sn*k)/a,yy=(sn*j+cs*k)/bb;
                float op=sat((1-xx*xx-yy*yy)*3);
                if(op>0)blend(x+j,y+k,op*(.39f+.42f*z),255,183+38*g,201+28*g);
            }
        }else{
            float s=(1.4+3.3*z*z)*(dust?.82:1);
            if(snow)gleam(x,y,s,s,.26+.4*g,193,213,255);
            else gleam(x,y,s,s,.15f+.51f*g);
        }
    }
}
int main(int argc,char**argv){
    int id,first,end,spoken; string shot; bool arabic=argc>1;
    ifstream plan("shots");
    auto logoPixels=readfile("leaf.rgba");
    while(plan>>id>>first>>end>>shot>>spoken){
        auto txt=readfile(to_string(id)+".txtlayer",true);
        int n=end-first;
        for(int f=0;f<n;f++){
            float u=float(f)/(n-1),t=f/24.f,e=.52f*u+.48f*smooth(u);
            float opacity=1,fade=1;
            int reveal=W;
            float zoom=1.012f+.063f*(id%3==0?1-e:e),gain=1,shadow=(id==1||id==3)?.52f:0;
            float ax=.5f,ay=.46f;
            string name=shot;
            if(shot=="tap"){
                int remain=n-f;
                name=(remain>18)?"tap1":((remain>13)?"tap":((remain>11)?"tap2":((remain>8)?"tap3":"tap4")));
                zoom=1.01f+.056f*e;ay=.69f;
            }
            if(id==2){ax=.62f;zoom=1.015f+.097f*e;}
            if(id==3){ax=.36f;ay=.3f;zoom=1.025f+.072f*e;gain=1-.28f*smooth((u-.61f)*2.65f);}
            if(id==4){zoom=1.32f-.12f*e;ay=.59f;}
            if(id==5||id==8||id==16||id==35||id==39||id==49)zoom=1.102f-.09f*e;
            if(id==6){gain=.66f;opacity=smooth((u-.04f)*4.3f)*smooth((1-u)*5);}
            if(id==7||id==24||id==46)ax=.67f;
            if(id==9){zoom=1.108f-.102f*e;ax=.73f;}
            if(id==11||id==12){zoom=1.014f+(.04f*(id==11?u:1+u));ax=.41f;ay=.66f;}
            if(id==13)zoom=1.035f+.22f*e;
            if(id==15)zoom=1.012f+.13f*e;
            if(id==20)name="grief"+to_string(f<22?1:f<35?2:f<74?3:4);
            if(id==24)name="master"+to_string(f<13?2:f<66?3:4);
            if(id==26){name="master"+to_string(f<29?1:f<52?2:f<91?3:4);zoom=1.18f+.036f*e;ax=.63f;ay=.35f;}
            if(id==28)reveal=min(959,424+(int)(max(0.f,t-.22f)*12)*21);
            if(id==29)zoom=1;
            if(id==33||id==34)zoom=1.055f-.045f*(id==33?u*.30f:.30f+.70f*u);
            if(id==40)name="curl"+to_string(f<12?1:f<18?2:f<25?3:f<46?4:f<55?3:f<62?2:1);
            if(id==41){zoom=1.012f+.18f*e;ax=.78f;}
            if(id==44){zoom=1.12f;ax=.15f+.7f*e;}
            if(id==47)name="smile"+to_string(f<14?1:f<48?2:f<61?3:4);
            float sc=816.f/W/zoom,cx=408+(1-1/zoom)*816*(ax-.5f),cy=229.5f+(1-1/zoom)*459*(ay-.5f);
            auto X=[&](float x){return 640+(x-cx)/sc;};
            auto Y=[&](float y){return 360+(y-cy)/sc;};
            if(shot=="end"){
                for(int y=0;y<H;y++)for(int x=0;x<W;x++){
                    auto p=&canvas[(y*W+x)*3];
                    float a=(x-640)/800.f,b=(y-290)/550.f,k=sat(1.f-a*a-b*b);
                    p[0]=6+10*k;p[1]=12+11*k;p[2]=24+13*k;
                }
                opacity=smooth(u*4);fade=smooth((1-u)*6);
                logo(logoPixels,640,244,opacity);
            }else if(shot=="block"||shot=="guide"){
                bool block=shot=="block";
                float s=(block?.47f:.62f)*(1-.036f*e);
                shoot(plate(name),450,1000,s,225,block?224:366,1,0);
            }else if(shot=="bridge"){
                shoot(plate("river"),1672,941,1.297f,836,470.5,1,0);
                runner(f,u);
            }else{
                shoot(plate(name),816,459,sc,cx,cy,gain,shadow);
            }
            if(id==12)gleam(X(643),Y(310),125,47,.23f+.18f*sinf(2.4*t),64,154,255);
            if(id==13)glint(X(399),Y(224),.5f+1.25f*smooth(u));
            if(id==14||id==15){
                float pos=id==14?e:1.55f*u+.45f*u*u;
                for(int j=55;j>=0;j--){
                    float v=pos-.0015f*j;
                    if(id==15)v=fract(v);
                    if(v<0)continue;
                    auto [x,y]=travel(id==14?road:ring,v);
                    gleam(X(x),Y(y),8,8,.35f*(1-j/56.f));
                    if(!j)glint(X(x),Y(y),1.2f);
                }
            }
            if(id==16)gleam(X(470),Y(212),124,196,.11f+.06f*sinf(t*2),100,209,255);
            if(id==25)glint(X(415),Y(252),.81f*max(0.f,1.f-abs(3.1f*t-.91f)));
            if(id==29)logo(logoPixels,890,220,1.f);
            if(id==42||id==45||id==49)for(int j=0;j<55;j++){
                float a=randomN(37*j+81);
                float y=id==45?412+128*a:416+302*a;
                float x=id==49?978+230*randomN(j*23+1):(id==45?900.f:640.f)+(randomN(42*j+128)-.5f)*310;
                gleam(x,y,8+14*a,1.2f+1.8f*a,.46f*sat(sinf(t*5+13*j)));
            }
            atmosphere(id,t);
            if(id==49)fade=1-.67f*smooth((u-.84f)*6.25f);
            vignette(fade,spoken);
            if(spoken)opacity*=smooth(f/4.f)*smooth((n-1-f)/4.f);
            type(txt,opacity*fade,reveal,arabic && spoken);
            if(id==29){
                int width=roundf(157*smooth((t-.37f)/1.92f));
                for(int j=367;j<=374;j++)for(int x=812;x<812+width;x++)blend(x,j,1,252,205,127);
            }
            if(fwrite(canvas.data(),1,canvas.size(),stdout)!=canvas.size())return 2;
        }
    }
}

