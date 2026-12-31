package com.celular.fab;

public final class ViewportEvent {
    public static final class ComputeFov {
        private final boolean configurado;
        private double fov;

        public ComputeFov(double fov, boolean configurado) {
            this.fov = fov;
            this.configurado = configurado;
        }

        public double getFOV() {
            return fov;
        }

        public void setFOV(double f) {
            fov = f;
        }

        public boolean usedConfiguredFov() {
            return configurado;
        }
    }
}
