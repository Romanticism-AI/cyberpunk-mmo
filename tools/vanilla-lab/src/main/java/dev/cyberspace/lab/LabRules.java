package dev.cyberspace.lab;

/** Presentation fixture only; never import these stages into the production ledger. */
public final class LabRules {
    private LabRules() {}
    public enum Action { RECOVER, EXCHANGE, INSTALL, ARM, FINISH }
    public enum Item {
        RESOURCE(710001, "Condensado de prueba"),
        IMPLANT(710002, "Implante óptico de prueba"),
        PULSE(710003, "Pulso de prueba"),
        CREATURE(710004, "Constructo de drenaje"),
        LOOT(710005, "Núcleo recuperado");
        public final int model;
        public final String title;
        Item(int model, String title) { this.model = model; this.title = title; }
    }
    public static int next(int stage, Action action, boolean authorized, boolean provenance, boolean capacity) {
        if (stage < 0 || stage >= Action.values().length || action == null || !authorized || !provenance || !capacity)
            return stage;
        return action.ordinal() == stage ? stage + 1 : stage;
    }
}
