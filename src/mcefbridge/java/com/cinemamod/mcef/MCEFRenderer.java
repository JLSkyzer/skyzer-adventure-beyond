package com.cinemamod.mcef;

/** Vue sur la texture du vrai navigateur : ne crée ni ne détruit rien lui-même. */
public class MCEFRenderer extends fr.eriniumgroup.mcef.client.MCEFRenderer {

    private final fr.eriniumgroup.mcef.client.MCEFRenderer real;

    MCEFRenderer(fr.eriniumgroup.mcef.client.MCEFRenderer real) {
        super(real.isTransparent());
        this.real = real;
    }

    @Override
    public void initialize() {}

    @Override
    public int getTextureID() {
        return real.getTextureID();
    }
}
