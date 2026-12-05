package cn.duhang.phoneboxlite;
public final class GeometryTest {
    static int passed;
    static void check(boolean c,String s){if(!c)throw new AssertionError(s);passed++;}
    public static void main(String[] args){
        int[][] screens={{1920,1002,12,6},{780,334,12,6},{360,720,6,12},{1080,1840,6,12},{1280,800,12,9},{80,50,12,6}};
        for(int[] s:screens){
            PanelLayout.Geometry g=new PanelLayout.Geometry(s[0],s[1],s[2],s[3],14,10,8);
            check(g.start(0,false)==g.padX&&g.start(0,true)==g.padY,"first cell");
            check(g.end(s[2],false)==s[0]-g.padX&&g.end(s[3],true)==s[1]-g.padY,"last cell reaches screen edge");
            for(boolean v:new boolean[]{false,true}){
                int n=v?s[3]:s[2];for(int i=0;i<n;i++){
                    check(g.end(i+1,v)>g.start(i,v),"positive cell");
                    if(i<n-1)check(g.start(i+1,v)-g.end(i+1,v)==g.gap,"exact gap");
                }
            }
            check(g.end(4,true)<g.end(s[3],true),"upper/lower split");
        }
        System.out.println("GeometryTest: "+passed+" assertions passed");
    }
}