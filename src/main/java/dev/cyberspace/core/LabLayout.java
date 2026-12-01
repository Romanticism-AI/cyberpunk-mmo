package dev.cyberspace.core;

import dev.cyberspace.core.Rules.Role;
/** Local 2-D block markers, independent of Minecraft. The world adapter places them at floor Y=100. */
public final class LabLayout {
    private LabLayout(){}
    public static final int WIDTH=32, DEPTH=24, FLOOR=100;
    public record Point(int x,int z){}
    public static Point home(Role r){return switch(r){case C->new Point(3,3);case A->new Point(3,20);case B->new Point(28,20);};}
    public static Point cover(Role r){return r==Role.A?new Point(13,12):new Point(17,12);}
    public static Point exposure(Role r){return r==Role.A?new Point(12,19):new Point(19,19);}
    public static Point[] route(Role r){return switch(r){case C->new Point[]{new Point(8,6),new Point(10,18),new Point(23,18),new Point(23,5)};case A->new Point[]{new Point(6,19),new Point(12,19),new Point(10,19)};case B->new Point[]{new Point(25,19),new Point(19,19),new Point(21,19)};};}
    public static boolean solid(int x,int z){return x<=0||x>=WIDTH-1||z<=0||z>=DEPTH-1||x==15&&z>=8&&z<=15;}
    public static boolean protectedArea(double x,double z){return x<6&&z<7||x<5&&z>18||x>27&&z>18;}
}
