package dev.cyberspace.cyberware;

import java.util.*;

/** Pure, immutable domain rules. Server owns all mutations; no client-provided stats. */
public final class Cyberware {
    private Cyberware(){}
    public static final int CAPACITY=10; // Initial pilot budget; progression will unlock higher capacity.
    public enum Slot { ARM_LEFT, ARM_RIGHT, LEG_LEFT, LEG_RIGHT, EYES, NERVOUS, CIRCULATORY, SKELETON, SKIN, OS, CORTEX, HANDS }
    public enum Stat { WORK_SPEED, MOVE_SPEED, ARMOR, SAFE_FALL, KNOCKBACK, JUMP, ATTACK_SPEED, COOLDOWN, SCAN_RANGE, FALL_REDUCTION }
    public enum Maker {
        CIVIL("Nexo Cívico",0xff81bdcf), CHATARREROS("Chatarreros",0xffd5a158), QUIMIOBARONES("Quimiobarones",0xffb68ad9),
        MILITECH("Militech",0xff9aabb7), TRAUMA("Trauma Team",0xff63d7bb);
        public final String label;public final int color;
        Maker(String label,int color){this.label=label;this.color=color;}
    }
    public enum Ability { NONE, LOW_LIGHT, SALVAGE_SCAN, RUSH, BRACE, STABILIZE, WORK_BURST, FIELD_PATCH, DIAGNOSTIC, KICKSTART }
    public record Pulse(int duration,int cooldown,int exhaustion){
        public Pulse{if(duration<0||cooldown<0||exhaustion<0)throw new IllegalArgumentException();}
    }
    public record Part(String id,String label,Slot slot,int capacity,int price,Map<Stat,Double> stats,Ability ability,Pulse pulse,String appearance,Maker maker,String origin,String tradeoff){
        public Part {
            Objects.requireNonNull(id);Objects.requireNonNull(label);Objects.requireNonNull(slot);Objects.requireNonNull(ability);Objects.requireNonNull(appearance);Objects.requireNonNull(maker);
            stats=Map.copyOf(stats);
            if(capacity<=0||capacity>CAPACITY||price<0||stats.values().stream().anyMatch(v->!Double.isFinite(v)||v<-.25||v>8))throw new IllegalArgumentException("Invalid part");
            if(ability==Ability.NONE&&pulse.cooldown()!=0||ability!=Ability.NONE&&pulse.cooldown()<=0)throw new IllegalArgumentException("Invalid pulse");
        }
        public double stat(Stat s){return stats.getOrDefault(s,0d);}
    }
    private static final Pulse PASSIVE=new Pulse(0,0,0);
    // IDs stay stable for previous saves; names and fictional provenance may evolve.
    public static final List<Part> CATALOG=List.of(
        new Part("arm_r1","Mordaza H-12 · der.",Slot.ARM_RIGHT,4,90,Map.of(Stat.WORK_SPEED,.20),Ability.NONE,PASSIVE,"arm_r1",Maker.CHATARREROS,"Actuador recuperado de una prensa industrial. Mantiene presión estable al desarmar chatarra.","Acelera recuperación, no aumenta botín."),
        new Part("arm_l1","Mordaza H-12 · izq.",Slot.ARM_LEFT,4,90,Map.of(Stat.WORK_SPEED,.20),Ability.NONE,PASSIVE,"arm_l1",Maker.CHATARREROS,"Adaptación izquierda de la prensa H-12, con cableado a la vista.","Consume cuatro unidades de capacidad; no duplica un lote."),
        new Part("leg_r1","Tránsito M-4",Slot.LEG_RIGHT,4,100,Map.of(Stat.MOVE_SPEED,.12),Ability.NONE,PASSIVE,"leg_r1",Maker.CIVIL,"Prótesis de reparto urbano, ligera y mantenible.","Movilidad pasiva; sin salto ni teletransporte."),
        new Part("eye_l1","Lumen C-2",Slot.EYES,3,75,Map.of(),Ability.LOW_LIGHT,new Pulse(200,600,0),"eye_l1",Maker.CIVIL,"Óptica civil de bajo consumo para operarios nocturnos.","Diez segundos de visión; treinta de recarga."),
        new Part("dermal_1","Bastión S-4",Slot.SKIN,5,110,Map.of(Stat.ARMOR,2d),Ability.NONE,PASSIVE,"",Maker.MILITECH,"Placas internas de protección estandarizada.","Ocupa capacidad; no sustituye ropa ni armadura."),
        new Part("eye_scrap","Sabueso S-6",Slot.EYES,4,115,Map.of(),Ability.SALVAGE_SCAN,new Pulse(0,400,0),"eye_scrap",Maker.CHATARREROS,"Lee la firma de nodos recuperables expuestos, diseñado para desguaces.","Escanea nodos reales visibles a 16 bloques; no revela a través de paredes."),
        new Part("eye_mil","Centinela M-7",Slot.EYES,4,145,Map.of(),Ability.LOW_LIGHT,new Pulse(360,900,0),"eye_mil",Maker.MILITECH,"Óptica de guardia para turnos prolongados en instalaciones industriales.","Visión de dieciocho segundos; mayor precio, capacidad y recarga."),
        new Part("circulatory_chem","Pulso V-9",Slot.CIRCULATORY,5,155,Map.of(),Ability.RUSH,new Pulse(100,900,3),"",Maker.QUIMIOBARONES,"Amplificador circulatorio experimental de laboratorio clandestino.","Ráfaga de cinco segundos; consume energía alimentaria y comparte recarga."),
        new Part("skeleton_mil","Anclaje M-6",Slot.SKELETON,5,180,Map.of(Stat.MOVE_SPEED,-.05,Stat.ARMOR,1d),Ability.BRACE,new Pulse(100,800,0),"",Maker.MILITECH,"Refuerzo de impacto que bloquea temporalmente articulaciones.","Resistencia breve; penalización permanente del 5% de movilidad."),
        new Part("circulatory_trauma","Reanimador T-3",Slot.CIRCULATORY,5,175,Map.of(),Ability.STABILIZE,new Pulse(100,1800,2),"",Maker.TRAUMA,"Asistencia autónoma de emergencia para pacientes durante traslado.","Solo por debajo de media salud; no reemplaza al equipo médico."),
        new Part("arm_r2","Trinquete R-8 · der.",Slot.ARM_RIGHT,5,135,Map.of(Stat.WORK_SPEED,0.35,Stat.MOVE_SPEED,-0.05),Ability.WORK_BURST,new Pulse(0,500,1),"arm_r2",Maker.CHATARREROS,"Brazo de un viejo elevador de desguace con trinquete neumático.","Reduce hasta 10 ticks de una extracción reservada; pesa al caminar."),
        new Part("arm_l2","Trinquete R-8 · izq.",Slot.ARM_LEFT,5,135,Map.of(Stat.WORK_SPEED,0.35,Stat.MOVE_SPEED,-0.05),Ability.WORK_BURST,new Pulse(0,500,1),"arm_l2",Maker.CHATARREROS,"El mismo actuador neumático, invertido con soldaduras de campo.","Acelera una extracción ya iniciada; no aumenta el lote."),
        new Part("arm_r3","Quimera Q-4 · der.",Slot.ARM_RIGHT,4,145,Map.of(Stat.ATTACK_SPEED,0.12),Ability.FIELD_PATCH,new Pulse(0,1000,1),"arm_r3",Maker.QUIMIOBARONES,"Músculo sintético con terminal de microreparación de emergencia.","Consume un kit real para reparar una prenda dañada."),
        new Part("arm_l3","Quimera Q-4 · izq.",Slot.ARM_LEFT,4,145,Map.of(Stat.ATTACK_SPEED,0.12),Ability.FIELD_PATCH,new Pulse(0,1000,1),"arm_l3",Maker.QUIMIOBARONES,"Prótesis experimental de fibra tensada y conductos visibles.","Necesita una prenda dañada y un kit físico."),
        new Part("leg_l1","Tránsito M-4 · izq.",Slot.LEG_LEFT,4,100,Map.of(Stat.MOVE_SPEED,0.12),Ability.NONE,PASSIVE,"leg_l1",Maker.CIVIL,"Prótesis de mensajería de bajo mantenimiento.","Movilidad pasiva, sin cambiar rutas ni saltar paredes."),
        new Part("leg_r2","Resorte C-9 · der.",Slot.LEG_RIGHT,4,125,Map.of(Stat.SAFE_FALL,2d,Stat.JUMP,0.08),Ability.KICKSTART,new Pulse(0,420,1),"leg_r2",Maker.CHATARREROS,"Amortiguador de montacargas adaptado a una pierna.","Impulso vertical desde suelo; nunca teletransporte."),
        new Part("leg_l2","Resorte C-9 · izq.",Slot.LEG_LEFT,4,125,Map.of(Stat.SAFE_FALL,2d,Stat.JUMP,0.08),Ability.KICKSTART,new Pulse(0,420,1),"leg_l2",Maker.CHATARREROS,"Resorte industrial reconstruido, placas sin pulir.","Impulso vertical desde suelo; recarga compartida."),
        new Part("leg_r3","Contrapeso M-11 · der.",Slot.LEG_RIGHT,5,165,Map.of(Stat.KNOCKBACK,0.18,Stat.FALL_REDUCTION,0.12,Stat.MOVE_SPEED,-0.03),Ability.NONE,PASSIVE,"leg_r3",Maker.MILITECH,"Pierna de aterrizaje para transporte de carga pesada.","Reduce impactos y retroceso, menor movilidad."),
        new Part("leg_l3","Contrapeso M-11 · izq.",Slot.LEG_LEFT,5,165,Map.of(Stat.KNOCKBACK,0.18,Stat.FALL_REDUCTION,0.12,Stat.MOVE_SPEED,-0.03),Ability.NONE,PASSIVE,"leg_l3",Maker.MILITECH,"Tobillo reforzado de descenso industrial.","Menos daño de caída y retroceso a cambio de velocidad."),
        new Part("eye_trauma","Vigía T-8",Slot.EYES,4,150,Map.of(),Ability.DIAGNOSTIC,new Pulse(0,360,0),"eye_trauma",Maker.TRAUMA,"Óptica clínica que identifica pacientes visibles con lesiones.","Informa salud relativa de habitantes cercanos; sin atravesar muros."),
        new Part("nervous_scrap","Relé Chispa R-3",Slot.NERVOUS,3,80,Map.of(Stat.WORK_SPEED,0.15),Ability.NONE,PASSIVE,"",Maker.CHATARREROS,"Relé de maquinaria reciclada que sincroniza mano y herramienta.","Extracción más rápida; no aumenta cantidad."),
        new Part("nervous_mil","Reflejo Centinela N-5",Slot.NERVOUS,4,150,Map.of(Stat.KNOCKBACK,0.12,Stat.ATTACK_SPEED,0.1),Ability.NONE,PASSIVE,"",Maker.MILITECH,"Control neuromotor diseñado para mantener estabilidad bajo impacto.","Mejora respuesta física, no acelera el reloj."),
        new Part("nervous_chem","Nervio Fulgor V-2",Slot.NERVOUS,4,145,Map.of(),Ability.RUSH,new Pulse(80,760,2),"",Maker.QUIMIOBARONES,"Conducción sintética de impulsos para huidas cortas.","Cuatro segundos de aceleración; consume energía."),
        new Part("circulatory_civil","Bomba de Turno C-5",Slot.CIRCULATORY,3,95,Map.of(Stat.FALL_REDUCTION,0.08),Ability.NONE,PASSIVE,"",Maker.CIVIL,"Circuito de amortiguación vascular para operarios de altura.","Menos daño de caída; no restaura salud por sí solo."),
        new Part("skeleton_scrap","Jaula industrial J-7",Slot.SKELETON,4,100,Map.of(Stat.ARMOR,1d,Stat.SAFE_FALL,1d),Ability.NONE,PASSIVE,"",Maker.CHATARREROS,"Costillas de aleación reutilizada con amortiguadores.","Protección y tolerancia a caídas; consume capacidad."),
        new Part("skeleton_trauma","Malla Ortopédica T-6",Slot.SKELETON,4,130,Map.of(Stat.FALL_REDUCTION,0.2,Stat.KNOCKBACK,0.1),Ability.NONE,PASSIVE,"",Maker.TRAUMA,"Malla de soporte para pacientes con fracturas.","Menos impacto sin aumentar curación."),
        new Part("skin_scrap","Costra R-10",Slot.SKIN,4,85,Map.of(Stat.ARMOR,2d,Stat.MOVE_SPEED,-0.04),Ability.NONE,PASSIVE,"skin_scrap",Maker.CHATARREROS,"Placas de descarte remachadas bajo la piel.","Protección económica con pérdida de movilidad."),
        new Part("skin_chem","Membrana Ámbar Q-3",Slot.SKIN,4,155,Map.of(Stat.ARMOR,1d),Ability.BRACE,new Pulse(80,700,1),"skin_chem",Maker.QUIMIOBARONES,"Membrana ficticia que se endurece al recibir una señal.","Resistencia de cuatro segundos y coste energético."),
        new Part("os_deck","Cyberdeck N-1",Slot.OS,4,135,Map.of(),Ability.NONE,PASSIVE,"",Maker.CIVIL,"Interfaz neural reprogramable con memoria limitada; permite programas de mantenimiento y sondeo aprendidos.","Ocupa el sistema operativo; sin programas aprendidos no ejecuta hacks."),
        new Part("os_scrap","Desguace OS / Raptor",Slot.OS,5,130,Map.of(Stat.WORK_SPEED,0.1),Ability.WORK_BURST,new Pulse(0,360,1),"",Maker.CHATARREROS,"Controlador pirateado de una grúa, optimizado para una operación de extracción.","Acelera trabajo reservado, nunca crea materiales."),
        new Part("os_mil","Baluarte OS / M-20",Slot.OS,6,210,Map.of(Stat.KNOCKBACK,0.1),Ability.BRACE,new Pulse(160,1000,1),"",Maker.MILITECH,"Controlador de coordinación defensiva de operativos.","Ocho segundos de resistencia; recarga larga."),
        new Part("os_trauma","Triaje OS / T-12",Slot.OS,5,200,Map.of(Stat.SCAN_RANGE,4d),Ability.DIAGNOSTIC,new Pulse(0,240,0),"",Maker.TRAUMA,"Sistema de evaluación clínica de campo.","Diagnóstico visible ampliado, no cura a terceros."),
        new Part("cortex_civil","Agenda C-1",Slot.CORTEX,2,75,Map.of(Stat.COOLDOWN,0.1),Ability.NONE,PASSIVE,"",Maker.CIVIL,"Coprocesador doméstico que organiza ciclos de módulos.","Recarga global 10% menor, sin reiniciar tiempos vigentes."),
        new Part("cortex_scrap","Cerebro de Lata R-4",Slot.CORTEX,3,100,Map.of(Stat.COOLDOWN,0.15,Stat.WORK_SPEED,0.1),Ability.NONE,PASSIVE,"",Maker.CHATARREROS,"Controlador industrial reprogramado, cables de servicio externos.","Menos recarga y recuperación más rápida."),
        new Part("cortex_mil","Matriz Foco M-9",Slot.CORTEX,4,175,Map.of(Stat.COOLDOWN,0.2,Stat.SCAN_RANGE,3d),Ability.NONE,PASSIVE,"",Maker.MILITECH,"Coprocesador militar que filtra señales y regula módulos.","Escaneo más amplio y menor recarga; capacidad elevada."),
        new Part("hands_scrap","Garras de Banco R-2",Slot.HANDS,3,85,Map.of(Stat.WORK_SPEED,0.25),Ability.NONE,PASSIVE,"hands_scrap",Maker.CHATARREROS,"Dedos con mordazas de sujeción y adaptadores de herramientas.","Recuperación más rápida sin duplicar materiales."),
        new Part("hands_civil","Manos de Taller C-6",Slot.HANDS,3,110,Map.of(Stat.WORK_SPEED,0.1),Ability.FIELD_PATCH,new Pulse(0,800,0),"hands_civil",Maker.CIVIL,"Microactuadores de precisión para reparación de ropa de trabajo.","Consume un kit de reparación por prenda."),
        new Part("hands_mil","Guante Neuronal M-3",Slot.HANDS,4,150,Map.of(Stat.ATTACK_SPEED,0.18,Stat.KNOCKBACK,0.08),Ability.NONE,PASSIVE,"hands_mil",Maker.MILITECH,"Interfaces de agarre que estabilizan equipo en movimiento.","Agarre y velocidad de ataque, sin disparos automáticos.")
    );
    public static final int REMOVAL_FEE=15;
    public static int surgeryPrice(Part p,boolean replace){return Math.addExact(p.price(),replace?REMOVAL_FEE:0);}
    public static Optional<Part> find(String id){return CATALOG.stream().filter(p->p.id().equals(id)).findFirst();}
    public enum Result { OK, UNKNOWN, OCCUPIED, CAPACITY, MISSING, COOLDOWN, NO_ABILITY }
    public record Change(Result result,Profile profile){}
    public record Profile(Map<Slot,String> installed,long readyAt,long revision){
        public Profile {
            installed=Map.copyOf(installed);
            if(readyAt<0||revision<0)throw new IllegalArgumentException("Invalid time or revision");
            int used=0;
            for(var e:installed.entrySet()){
                Part p=find(e.getValue()).orElseThrow(()->new IllegalArgumentException("Unknown part: "+e.getValue()));
                if(p.slot()!=e.getKey())throw new IllegalArgumentException("Wrong slot");
                used+=p.capacity();
            }
            if(used>CAPACITY)throw new IllegalArgumentException("Invalid capacity");
        }
        public static Profile empty(){return new Profile(Map.of(),0,0);}
        public int used(){return installed.values().stream().map(Cyberware::find).map(Optional::orElseThrow).mapToInt(Part::capacity).sum();}
        public double stat(Stat stat){return installed.values().stream().map(Cyberware::find).map(Optional::orElseThrow).mapToDouble(p->p.stat(stat)).sum();}
        public boolean has(Ability a){return a!=Ability.NONE&&installed.values().stream().map(Cyberware::find).map(Optional::orElseThrow).anyMatch(p->p.ability()==a);}
        public Map<Slot,String> appearance(){
            var result=new EnumMap<Slot,String>(Slot.class);
            installed.forEach((slot,id)->{String visual=find(id).orElseThrow().appearance();if(!visual.isEmpty())result.put(slot,visual);});
            return Map.copyOf(result);
        }
        public Change install(String id){
            var maybe=find(id);if(maybe.isEmpty())return new Change(Result.UNKNOWN,this);
            Part p=maybe.get();
            if(installed.containsKey(p.slot()))return new Change(Result.OCCUPIED,this);
            if(used()+p.capacity()>CAPACITY)return new Change(Result.CAPACITY,this);
            var next=new EnumMap<Slot,String>(Slot.class);next.putAll(installed);next.put(p.slot(),id);
            return new Change(Result.OK,new Profile(next,readyAt,Math.incrementExact(revision)));
        }
        public Change remove(Slot slot){
            if(!installed.containsKey(slot))return new Change(Result.MISSING,this);
            var next=new EnumMap<Slot,String>(Slot.class);next.putAll(installed);next.remove(slot);
            // Reinstalling the eye cannot reset its cooldown.
            return new Change(Result.OK,new Profile(next,readyAt,Math.incrementExact(revision)));
        }
        public Change activate(long tick){
            return installed.values().stream().sorted().map(Cyberware::find).map(Optional::orElseThrow).filter(p->p.ability()!=Ability.NONE).findFirst()
                .map(p->activate(p.id(),tick)).orElse(new Change(Result.NO_ABILITY,this));
        }
        public Change activate(String id,long tick){
            var part=find(id);
            if(part.isEmpty()||!installed.containsValue(id)||part.get().ability()==Ability.NONE)return new Change(Result.NO_ABILITY,this);
            if(tick<0||tick<readyAt)return new Change(Result.COOLDOWN,this);
            return new Change(Result.OK,new Profile(installed,Math.addExact(tick,cooldown(part.get())),Math.incrementExact(revision)));
        }
        public int cooldown(Part p){return Math.max(1,(int)Math.ceil(p.pulse().cooldown()*(1-Math.min(.30,stat(Stat.COOLDOWN)))));}
        public double scanRange(){return Math.min(24,16+stat(Stat.SCAN_RANGE));}
        public int recoveryTicks(){return Math.max(20,(int)Math.ceil(40/(1+stat(Stat.WORK_SPEED))));}
    }
}
