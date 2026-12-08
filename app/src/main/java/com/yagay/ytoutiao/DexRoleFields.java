package com.yagay.ytoutiao;

import java.io.*;
import java.nio.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.*;

/** Bounded DEX field-role discovery. A literal must lead to exactly one typed field and the expected API call. */
final class DexRoleFields {
    record Role(String owner,String literal,boolean write){}
    private static final int MAX_DEX=64*1024*1024;
    static Map<Role,String> scan(List<String> paths,Set<Role> roles)throws IOException{
        Map<Role,Set<String>> hits=new HashMap<>();
        for(String path:paths)try(ZipFile apk=new ZipFile(path)){
            for(ZipEntry e:Collections.list(apk.entries())){
                if(!e.getName().matches("classes[0-9]*\\.dex"))continue;
                if(e.getSize()<112||e.getSize()>MAX_DEX)throw new IOException("unsupported DEX size");
                byte[] bytes;
                try(InputStream in=apk.getInputStream(e)){bytes=in.readNBytes(MAX_DEX+1);}
                if(bytes.length!=e.getSize()||bytes.length>MAX_DEX)throw new IOException("DEX length");
                try{new Dex(bytes).scan(roles,hits);}catch(RuntimeException failure){throw new IOException("invalid DEX",failure);}
            }
        }
        Map<Role,String> out=new HashMap<>();
        for(var e:hits.entrySet())if(e.getValue().size()==1)out.put(e.getKey(),e.getValue().iterator().next());
        return Map.copyOf(out);
    }
    private static final class Dex {
        final ByteBuffer d;final byte[] bytes;final int sn,so,tn,to,fn,fo,mn,mo,cn,co;
        Dex(byte[] b){bytes=b;d=ByteBuffer.wrap(b).order(ByteOrder.LITTLE_ENDIAN);
            if(b[0]!='d'||b[1]!='e'||b[2]!='x'||b[3]!='\n'||u(40)!=0x12345678)throw new IllegalArgumentException("DEX header");
            sn=u(56);so=u(60);tn=u(64);to=u(68);fn=u(80);fo=u(84);mn=u(88);mo=u(92);cn=u(96);co=u(100);
            check(sn,so,4);check(tn,to,4);check(fn,fo,8);check(mn,mo,8);check(cn,co,32);
        }
        void check(int n,int off,int width){if(n<0||off<0||(long)off+(long)n*width>bytes.length)throw new IllegalArgumentException("DEX range");}
        int u(int p){return d.getInt(p);}int h(int p){return Short.toUnsignedInt(d.getShort(p));}
        int leb(int[] at){int v=0;for(int shift=0;shift<=28;shift+=7){int b=bytes[at[0]++]&255;v|=(b&127)<<shift;if(b<128)return v;}throw new IllegalArgumentException("ULEB");}
        String str(int index){if(index<0||index>=sn)throw new IllegalArgumentException("string");int[] at={u(so+4*index)};leb(at);int start=at[0],end=start;while(end<bytes.length&&bytes[end]!=0){if(end-start>65536)throw new IllegalArgumentException("string length");end++;}if(end>=bytes.length)throw new IllegalArgumentException("string end");return new String(bytes,start,end-start,StandardCharsets.UTF_8);}
        String type(int index){if(index<0||index>=tn)throw new IllegalArgumentException("type");return str(u(to+4*index));}
        int findType(String descriptor){int lo=0,hi=tn-1;while(lo<=hi){int mid=(lo+hi)>>>1;int cmp=type(mid).compareTo(descriptor);if(cmp==0)return mid;if(cmp<0)lo=mid+1;else hi=mid-1;}return -1;}
        String field(int index){if(index<0||index>=fn)throw new IllegalArgumentException("field");int p=fo+index*8;return type(h(p))+"->"+str(u(p+4))+":"+type(h(p+2));}
        String call(int index){if(index<0||index>=mn)throw new IllegalArgumentException("method");int p=mo+index*8;return type(h(p))+"->"+str(u(p+4));}
        void scan(Set<Role> roles,Map<Role,Set<String>> hits){
            Map<Integer,List<Role>> wanted=new HashMap<>();for(Role role:roles){int t=findType(role.owner());if(t>=0)wanted.computeIfAbsent(t,k->new ArrayList<>()).add(role);}
            if(wanted.isEmpty())return;
            for(int i=0;i<cn;i++){int p=co+i*32;List<Role> rs=wanted.get(u(p));if(rs==null)continue;int cl=u(p+24);if(cl==0)continue;
                int[] at={cl};int sf=leb(at),inf=leb(at),dm=leb(at),vm=leb(at);
                if(sf<0||inf<0||dm<0||vm<0||(long)sf+inf+dm+vm>100000)throw new IllegalArgumentException("class data");
                for(int j=0;j<sf+inf;j++){leb(at);leb(at);}
                for(int count:new int[]{dm,vm}){int idx=0;for(int j=0;j<count;j++){idx+=leb(at);leb(at);int code=leb(at);if(code==0)continue;
                    String name=str(u(mo+idx*8+4));for(Role role:rs)if(role.write()||name.equals("toString"))inspect(code,role,hits);
                }}
            }
        }
        void inspect(int code,Role role,Map<Role,Set<String>> hits){
            int count=u(code+12),p=code+16;check(count,p,2);if(count>60000)return;int end=p+count*2;
            boolean armed=false,api=false,after=false,ambiguous=false;String candidate=null;int remaining=0;
            while(p<end){int word=h(p),op=word&255,width=WIDTH[op];
                if(word==0x100)width=4+2*h(p+2);else if(word==0x200)width=2+4*h(p+2);else if(word==0x300){long w=4+((long)h(p+2)*Integer.toUnsignedLong(u(p+4))+1)/2;if(w>count)return;width=(int)w;}
                if(width<=0||(long)p+width*2>end)return;
                if(op==0x1a||op==0x1b){
                    if(armed&&candidate!=null&&api&&after&&!ambiguous)hits.computeIfAbsent(role,k->new HashSet<>()).add(candidate);
                    armed=role.literal().equals(str(op==0x1a?h(p+2):u(p+2)));api=false;after=false;ambiguous=false;candidate=null;remaining=32;
                }else if(armed){
                    if(--remaining<0){armed=false;}
                    else if(op>=0x6e&&op<=0x72||op>=0x74&&op<=0x78){
                        String invoked=call(h(p+2));
                        if(role.write()){
                            if(invoked.equals("Lorg/json/JSONObject;->optInt")||invoked.equals("Lorg/json/JSONObject;->optBoolean"))api=true;
                        }else if(invoked.equals("Ljava/lang/StringBuilder;->append")){
                            if(candidate==null)api=true;else after=true;
                        }
                    }else if(op==(role.write()?0x5c:0x55)){
                        String f=field(h(p+2));if(f.startsWith(role.owner()+"->")&&f.endsWith(":Z")){
                            if(!api||candidate!=null)ambiguous=true;else{candidate=f;if(role.write())after=true;}
                        }
                    }
                }
                p+=width*2;
            }
            if(armed&&candidate!=null&&api&&after&&!ambiguous)hits.computeIfAbsent(role,k->new HashSet<>()).add(candidate);
        }
    }
    private static final int[] WIDTH=new int[256];
    static{
        Arrays.fill(WIDTH,1);
        for(int op:new int[]{2,5,8,0x13,0x15,0x16,0x19,0x1a,0x1c,0x1f,0x20,0x22,0x23,0x29,0xfe,0xff})WIDTH[op]=2;
        for(int[] r:new int[][]{{0x2d,0x3d},{0x44,0x6d},{0x90,0xaf},{0xd0,0xe2}})for(int i=r[0];i<=r[1];i++)WIDTH[i]=2;
        for(int op:new int[]{3,6,9,0x14,0x17,0x1b,0x24,0x25,0x26,0x2a,0x2b,0x2c,0xfc,0xfd})WIDTH[op]=3;
        for(int[] r:new int[][]{{0x6e,0x72},{0x74,0x78}})for(int i=r[0];i<=r[1];i++)WIDTH[i]=3;
        WIDTH[0x18]=5;WIDTH[0xfa]=WIDTH[0xfb]=4;
    }
}
