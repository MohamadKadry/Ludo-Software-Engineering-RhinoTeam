package Model;
import java.util.*;
/** Physical squares and independent clockwise paths for each player. */
public final class Board {
    private final List<Square> route;
    private final Map<PlayerColor,List<Square>> homePaths, paths;
    Board(List<Square> route, Map<PlayerColor,List<Square>> home) {
        this(route,home,easyPaths(route));
    }
    Board(List<Square> route, Map<PlayerColor,List<Square>> home, Map<PlayerColor,List<Square>> paths) {
        this.route=List.copyOf(route); this.homePaths=freeze(home); this.paths=freeze(paths);
    }
    private static Map<PlayerColor,List<Square>> freeze(Map<PlayerColor,List<Square>> source) {
        var result=new EnumMap<PlayerColor,List<Square>>(PlayerColor.class);
        source.forEach((k,v)->result.put(k,List.copyOf(v))); return Collections.unmodifiableMap(result);
    }
    private static Map<PlayerColor,List<Square>> easyPaths(List<Square> route) {
        var result=new EnumMap<PlayerColor,List<Square>>(PlayerColor.class);
        for(var c:PlayerColor.values()) { var p=new ArrayList<Square>(); for(int i=0;i<route.size()-1;i++) p.add(route.get((c.startIndex()+i)%route.size())); /* start ... own arrow: 51 squares */ result.put(c,p); } return result;
    }
    public List<Square> route(){return route;}
    public int routeLength(){return route.size();}
    public int gridSize(){return switch(route.size()){case 52->15;case 116->17;case 188->19;default->throw new IllegalStateException();};}
    public List<Square> sharedPath(PlayerColor color){return paths.get(Objects.requireNonNull(color));}
    public List<Square> homePath(PlayerColor color){return homePaths.get(Objects.requireNonNull(color));}
    public int sharedLength(PlayerColor color){return sharedPath(color).size();}
    public int finishProgress(PlayerColor color){return sharedLength(color)+homePath(color).size()-1;}
    public int startIndex(PlayerColor color){return route.indexOf(sharedPath(color).get(0));}
    public int arrowIndex(PlayerColor color){return route.indexOf(sharedPath(color).get(sharedLength(color)-1));}
    public Square pieceSquare(PlayerColor color,int progress){return atProgress(color,progress);}
    public Square atProgress(PlayerColor color,int progress){
        if(progress<0 || progress>finishProgress(color)) throw new IllegalArgumentException("Invalid progress");
        int n=sharedLength(color); return progress<n?sharedPath(color).get(progress):homePath(color).get(progress-n);
    }
}
