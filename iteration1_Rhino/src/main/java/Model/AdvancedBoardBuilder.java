package Model;
import java.util.*;
import java.util.random.RandomGenerator;
final class AdvancedBoardBuilder {
    private static PlayerColor rotate(PlayerColor c){return switch(c){case GREEN->PlayerColor.RED;case YELLOW->PlayerColor.GREEN;case BLUE->PlayerColor.YELLOW;case RED->PlayerColor.BLUE;};}
    private static Cell shift(Cell c,int n){return new Cell(c.column()+n,c.row()+n);}
    private static List<Cell> ring(int lo,int hi){var r=new ArrayList<Cell>();for(int x=lo;x<=hi;x++)r.add(new Cell(x,lo));for(int y=lo+1;y<=hi;y++)r.add(new Cell(hi,y));for(int x=hi-1;x>=lo;x--)r.add(new Cell(x,hi));for(int y=hi-1;y>lo;y--)r.add(new Cell(lo,y));return r;}
    private static Cell start(PlayerColor c,int hi){return switch(c){case RED->new Cell(0,0);case GREEN->new Cell(hi,0);case YELLOW->new Cell(hi,hi);case BLUE->new Cell(0,hi);};}
    /** A colour's arrow on a ring. The arrows of one colour form a staircase towards the centre (V2 pictures):
     *  each outer ring's arrow is one square further back than the next ring's, so {@code k} = rings to the Easy ring - 1. */
    private static Cell arrow(PlayerColor c,int lo,int hi,int k){int mid=(lo+hi)/2;return switch(c){case RED->new Cell(lo,mid-1-k);case GREEN->new Cell(mid+1+k,lo);case YELLOW->new Cell(hi,mid+1+k);case BLUE->new Cell(mid-1-k,hi);};}
    static Board build(int depth,RandomGenerator random){int n=depth+1;return build(depth,random,new int[]{n,n,n},n);}
    /** The same board with a chosen number of question squares of each level and of surprise squares (custom games). */
    static Board build(int depth,RandomGenerator random,int[] questions,int surprises){
        Board easy=EasyBoardFactory.create(random); var rings=new ArrayList<List<Cell>>(); var all=new ArrayList<Square>(); int hi=14+2*depth;
        for(int layer=0;layer<depth;layer++){var ring=ring(layer,hi-layer);rings.add(ring);for(Cell cell:ring){Square s=new Square(cell,SquareType.REGULAR,null);for(var c:PlayerColor.values()){if(layer==0&&cell.equals(start(c,hi)))s=new Square(cell,SquareType.START,c);if(cell.equals(arrow(c,layer,hi-layer,depth-1-layer)))s=new Square(cell,SquareType.ARROW,c);}all.add(s);}}
        var inner=new ArrayList<Cell>();var home=new EnumMap<PlayerColor,List<Square>>(PlayerColor.class);
        for(Square s:easy.route()){Cell cell=shift(s.cell(),depth);inner.add(cell);all.add(s.type()==SquareType.ARROW?new Square(cell,SquareType.ARROW,rotate(s.color())):new Square(cell,SquareType.REGULAR,null));}
        rings.add(inner);
        for(var c:PlayerColor.values())home.put(rotate(c),easy.homePath(c).stream().map(s->new Square(shift(s.cell(),depth),SquareType.HOME,rotate(c))).toList());
        SpecialSquarePlacer.place(all,4*(depth+1),questions,surprises,random);
        var lookup=new HashMap<Cell,Square>();for(Square s:all)lookup.put(s.cell(),s);
        var paths=new EnumMap<PlayerColor,List<Square>>(PlayerColor.class);
        for(var c:PlayerColor.values()){
            var path=new ArrayList<Square>();
            for(int layer=0;layer<rings.size();layer++){
                var ring=rings.get(layer);int end=-1;for(int i=0;i<ring.size();i++){Square s=lookup.get(ring.get(i));if(s.type()==SquareType.ARROW&&s.color()==c)end=i;}
                int begin=layer==0?ring.indexOf(start(c,hi)):(end+1)%ring.size();
                for(int i=begin;;i=(i+1)%ring.size()){path.add(lookup.get(ring.get(i)));if(i==end)break;}
            }paths.put(c,path);
        }return new Board(all,home,paths);
    }
}
