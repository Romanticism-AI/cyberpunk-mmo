package dev.cyberspace.paper;

import java.util.*;
/** Diagnostic choices are grouped by mechanical, electrical and final inspection.
 * Fictional shop tasks; not real-world repair instructions. */
final class MechanicInspection {
    enum Action {
        ALIGN("Alinear acoplamiento"),REPLACE("Sustituir junta"),SECURE("Fijar soporte"),
        ISOLATE("Aislar módulo"),RESEAT("Reasentar conector"),CALIBRATE("Calibrar sensor"),
        TEST("Repetir prueba de carga"),TAG("Registrar trazabilidad"),CLEAN("Retirar residuo");
        final String label;Action(String label){this.label=label;}
    }
    enum Fault {
        OFFSET("Las marcas del eje no coinciden.",Action.ALIGN),
        SEAL("La junta está dañada; el cuerpo permanece intacto.",Action.REPLACE),
        LOOSE("El módulo está alineado pero el soporte vibra.",Action.SECURE),
        SHORT("El diagnóstico marca un módulo en cortocircuito.",Action.ISOLATE),
        CONNECTOR("El conector está fuera de su asiento.",Action.RESEAT),
        SENSOR("El sensor estable presenta un desfase de lectura.",Action.CALIBRATE),
        LOAD("La lectura en vacío es correcta; falta verificar bajo carga.",Action.TEST),
        SERIAL("La prueba es correcta, pero falta el identificador de lote.",Action.TAG),
        RESIDUE("La prueba es correcta; queda residuo en la carcasa.",Action.CLEAN);
        final String clue;final Action correct;
        Fault(String clue,Action correct){this.clue=clue;this.correct=correct;}
    }
    record Question(int serial,int stage,Fault fault,List<Action> options){}
    static Question question(UUID p,int serial,int stage){
        if(serial<=0||stage<0||stage>=3)throw new IllegalArgumentException();
        int seed=p.hashCode()^Integer.rotateLeft(serial*0x9e3779b9,stage*9);
        Fault fault=Fault.values()[stage*3+Math.floorMod(seed,3)];
        List<Action> options=new ArrayList<>(Arrays.asList(Action.values()).subList(stage*3,stage*3+3));
        Collections.rotate(options,Math.floorMod(seed>>>3,3));
        return new Question(serial,stage,fault,List.copyOf(options));
    }
    static int bonus(int correct){return Math.clamp(correct,0,3)*8;}
    private MechanicInspection(){}
}
