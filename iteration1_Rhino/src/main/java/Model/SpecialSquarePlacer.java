package Model;
import java.util.*;
import java.util.random.RandomGenerator;
final class SpecialSquarePlacer {
    static void place(List<Square> route,int protectedCount,int perDifficulty,int surprises,RandomGenerator random){
        var free=new ArrayList<Integer>(); for(int i=0;i<route.size();i++) if(route.get(i).type()==SquareType.REGULAR) free.add(i);
        for(int i=0;i<protectedCount;i++) set(route,free,SquareType.PROTECTED,null,random);
        for(var d:Difficulty.values()) for(int i=0;i<perDifficulty;i++) set(route,free,SquareType.QUESTION,d,random);
        for(int i=0;i<surprises;i++) set(route,free,SquareType.SURPRISE,null,random);
    }
    private static void set(List<Square> route,List<Integer> free,SquareType type,Difficulty d,RandomGenerator random){int i=free.remove(random.nextInt(free.size()));route.set(i,new Square(route.get(i).cell(),type,null,d));}
}
