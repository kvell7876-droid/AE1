import fake.*;
import java.lang.reflect.*;
import java.util.*;
import com.assetsextractor.core.*;

public class Main {
  static class TestModel extends BasicModelBase {
    public BasicModelRenderer root, chest, head, armL;
    public BasicModelRenderer[] tail = new BasicModelRenderer[2];
    public BasicModelRenderer hidden;
  }
  static Constructor<?> ctor;
  static Object box(int tu,int tv,float x,float y,float z,float dx,float dy,float dz,float d,boolean mirror,float tw,float th) throws Exception {
    return ctor.newInstance(tu,tv,x,y,z,dx,dy,dz,d,d,d,mirror,tw,th);
  }
  public static void main(String[] a) throws Exception {
    Class<?> mb = Class.forName("com.ilexiconn.llibrary.client.model.tools.AdvancedModelRenderer$ModelBox");
    ctor = mb.getConstructor(int.class,int.class,float.class,float.class,float.class,float.class,float.class,float.class,float.class,float.class,float.class,boolean.class,float.class,float.class);
    TestModel m = new TestModel(); m.textureWidth=128; m.textureHeight=64;
    Random r = new Random(42);
    List<float[]> inputs = new ArrayList<>(); List<Boolean> mirrors = new ArrayList<>();
    String[] names = {"root","chest","head","armL"};
    BasicModelRenderer[] parts = new BasicModelRenderer[4];
    for (int i=0;i<4;i++) { parts[i]=new BasicModelRenderer(128,64); m.boxList.add(parts[i]); }
    m.root=parts[0]; m.chest=parts[1]; m.head=parts[2]; m.armL=parts[3];
    parts[0].childModels.add(parts[1]); parts[1].childModels.add(parts[2]); parts[1].childModels.add(parts[3]);
    parts[1].defaultPositionY = 5.5f; parts[1].rotationPointY = 7f; parts[2].defaultRotationX = 0.5f;
    for (int i=0;i<60;i++) {
      int tu=r.nextInt(80), tv=r.nextInt(30);
      float x=r.nextInt(20)-10, y=r.nextInt(20)-10, z=r.nextInt(20)-10;
      float dx=1+r.nextInt(12), dy=1+r.nextInt(12), dz=1+r.nextInt(12);
      float d = (i%3==0) ? 0.25f*r.nextInt(5) : 0f;
      boolean mir = r.nextBoolean();
      if (i==5) { dx = 0; }            // a flat plane
      parts[i%4].cubeList.add(box(tu,tv,x,y,z,dx,dy,dz,d,mir,128,64));
      inputs.add(new float[]{tu,tv,x,y,z,dx,dy,dz,d, mir?1:0, i%4});
    }
    LLibraryReader.Result res = LLibraryReader.read(m);
    System.out.println("parts="+res.partCount+" cubes="+res.cubeCount+" inexact="+res.inexactCubes+" unnamed="+res.unnamed+" warnings="+res.warnings);
    // collect cubes in the same order as inputs per part
    Map<String,PartNode> byName = new HashMap<>();
    Deque<PartNode> q = new ArrayDeque<>(res.roots);
    while(!q.isEmpty()){ PartNode p=q.poll(); byName.put(p.name,p); q.addAll(p.children);}
    int bad=0; int[] idx = new int[4];
    for (float[] in : inputs) {
      int pi=(int)in[10]; PartNode p = byName.get(names[pi]); CubeNode c = p.cubes.get(idx[pi]++);
      boolean ok = c.origin[0]==in[2]&&c.origin[1]==in[3]&&c.origin[2]==in[4]&&c.size[0]==in[5]&&c.size[1]==in[6]&&c.size[2]==in[7]
        && Math.abs(c.inflate[0]-in[8])<1e-4 && Math.abs(c.u-in[0])<0.01 && Math.abs(c.v-in[1])<0.01 && c.uvExact
        && (in[5]==0 || c.mirror==(in[9]==1));
      if(!ok){ bad++; System.out.println("MISMATCH input="+Arrays.toString(in)+" got origin="+Arrays.toString(c.origin)+" size="+Arrays.toString(c.size)+" infl="+Arrays.toString(c.inflate)+" uv="+c.u+","+c.v+" mirror="+c.mirror+" exact="+c.uvExact); }
    }
    System.out.println("checked "+inputs.size()+" cubes, mismatches="+bad);
    System.out.println("names: "+byName.keySet());
    System.out.println("chest pivot(rest)="+Arrays.toString(byName.get("chest").pivot)+" current="+Arrays.toString(byName.get("chest").currentPivot));
    java.nio.file.Files.writeString(java.nio.file.Path.of(""+System.getProperty("java.io.tmpdir")+"/assets_extractor_sample.json"), ModelDocument.build("entity","test:thing","TestModel","TestRenderer","test:textures/entity/thing.png",res));
    if (bad>0) System.exit(1);
  }
}
