package dev.cyberspace.paper;
import java.util.UUID;
import static dev.cyberspace.paper.ResidentEconomy.Material.SCRAP;
/** Read-only first-session guidance. Never grants or settles anything remotely. */
final class Onboarding {
    record Step(String title,String detail,DistrictWayfinding.Destination destination){}
    static Step next(ResidentEconomy e,UUID p,int day,int hour){
        int stage=e.intro(p),held=e.count(p,SCRAP,false);
        String hours=hour>=6&&hour<18?"Mara atiende 06–18, si está en su puesto.":"Mara abre a las 06:00; explora mientras tanto.";
        if(stage==ResidentEconomy.NEW)return new Step("Presentarte a Mara","Acepta Una mano en el distrito. "+hours,DistrictWayfinding.Destination.MARA);
        if(stage==ResidentEconomy.ACTIVE&&held<2)return new Step("Recuperar chatarra original",held+"/2 CH · mano vacía, clic derecho en el bloque de hierro bruto, permanece cerca hasta completar.",DistrictWayfinding.Destination.STARTER_SALVAGE);
        if(stage==ResidentEconomy.ACTIVE)return new Step("Entregar el favor",e.remaining(p,day)==0?"Sin cupos ordinarios hasta el próximo día UTC.":"2 CH originales · 55 XP nominal · sin pago. "+hours,DistrictWayfinding.Destination.MARA);
        if(stage==ResidentEconomy.READY)return new Step("Reclamar mochila","Amplía el inventario de 9 a 18 espacios. "+hours,DistrictWayfinding.Destination.MARA);
        if(e.career(p)==null)return new Step("Elegir oficio","Elección permanente; compara las siete carreras con Mara. "+hours,DistrictWayfinding.Destination.MARA);
        return new Step("Comenzar tu carrera",description(e.career(p)),destination(e.career(p)));
    }
    static DistrictWayfinding.Destination destination(ResidentEconomy.Career c){
        return switch(c){
            case RECOVERY->DistrictWayfinding.Destination.STARTER_SALVAGE;
            case TRADER,LOGISTICS->DistrictWayfinding.Destination.NELA;
            case MECHANIC->DistrictWayfinding.Destination.TARO;
            case COOK->DistrictWayfinding.Destination.IVO;
            case CHEMIST->DistrictWayfinding.Destination.LAB;
            case RIPPERDOC->DistrictWayfinding.Destination.CLINIC;
        };
    }
    static String description(ResidentEconomy.Career c){
        return switch(c){
            case RECOVERY->"Extrae CH original, mejora herramientas y acepta limpieza. Vende a Nela.";
            case TRADER->"Compra y vende lotes; entrega pedidos de demanda en Nela. No ganas XP por reventa.";
            case LOGISTICS->"Reserva cargas reales en Nela, recoge y entrega a Taro antes del plazo.";
            case MECHANIC->"Fabrica herramientas, reserva kits y ensambla equipo en Taro.";
            case COOK->"Procesa alimento y completa pedidos con insumos y stock reales en Ivo.";
            case CHEMIST->"Practica filtración y sueros en U02; consigue botella y semillas en Ivo.";
            case RIPPERDOC->"Realiza prácticas y abastece C01; las operaciones avanzadas requieren otro residente.";
        };
    }
    private Onboarding(){}
}
