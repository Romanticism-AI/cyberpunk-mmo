package dev.cyberspace.workshop;

import java.util.Arrays;
import java.util.Random;

/** Pure game puzzle. The server holds the solution and accepts only grid indexes. */
final class RpgCircuit {
    static final int SIDE=4;
    final int[] cells=new int[16],target=new int[3],chosen={-1,-1,-1};
    int progress;boolean mistake;
    RpgCircuit(long seed){
        var random=new Random(seed);for(int i=0;i<16;i++)cells[i]=random.nextInt(6);
        int first=random.nextInt(4),row=1+random.nextInt(3),second=row*4+first;
        int col=(first+1+random.nextInt(3))%4,third=row*4+col;
        target[0]=cells[first];target[1]=cells[second];target[2]=cells[third];
    }
    enum Result { INVALID, WRONG, NEXT, COMPLETE }
    boolean legal(int index){
        if(index<0||index>=16||progress>=3||Arrays.stream(chosen).anyMatch(n->n==index))return false;
        if(progress==0)return index<4;
        int previous=chosen[progress-1];
        return progress==1?index%4==previous%4:index/4==previous/4;
    }
    boolean matches(int index){return legal(index)&&cells[index]==target[progress];}
    Result pick(int index){
        if(!legal(index))return Result.INVALID;if(!matches(index))return Result.WRONG;
        chosen[progress++]=index;return progress==3?Result.COMPLETE:Result.NEXT;
    }
}
