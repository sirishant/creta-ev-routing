package com.google.android.projection.protocol;

/**
 * What a car the E-GMP model wasn't made for does differently, by model code
 * (ro.build.product's first field). E-GMP cars, and every car without a profile, get
 * EGMP: the template's own values, so nothing changes for them. Road load per model
 * stays in EvModelTemplate.CAR_* (tools/build_ioniq5_model.py CAR_ROAD_LOAD).
 *
 * SU2IEV, Hyundai Creta Electric (India; 42 and 51.4 kWh packs, 400 V). Measured on a
 * 51.4 kWh car (issue #46):
 *  - HEV BMS_EVENERGYCAPA (0x35) answers 51400: 1 Wh steps, not 2 (its navigation
 *    app logs getEcoEVEnergyCapacity() = 51400);
 *  - the range the cluster shows is HEV ADDED_DIST_DATC_OFF (0x26) bits 8-23, km, as
 *    the car's own EV app reads it (hidden while DISPLAY_DTE_OFF 0x27 is 1); the
 *    navigation battery packet's DTE and HEV ELECTRIC_DTE / TOTAL_DTE aren't sent;
 *  - DC charging, fitted to seven sessions (3-88 %, chargers up to ~75 kW): 46 kW at
 *    0 %, 62-66 kW from 8 % to 58 %, then a thermal step-down to ~21 kW at 80 %;
 *    charge efficiency 0.875 (55 kWh billed per 100 %, 48 kWh usable);
 *  - usable energy about 47 kWh (ENERGYMAP 0x31 at 76 % SOC); the cluster shows
 *    about 1 % when it reaches 0;
 *  - CCS2 and Type 2 inlets; front motor 126 kW (51.4 kWh) / 99 kW (42 kWh),
 *    Hyundai India's figures; mass 1727 kg (kerb 1577 kg + 150 kg);
 *  - climate on/off from the climate control's own state: HEV DATC_CLMTPWRCNSMPTN_W (0x4f),
 *    E-GMP's climate power, reads 65535 on every row of 400 logs. In 533,000 logged rows
 *    DATC OpSts is 1 while the climate runs and 2 once it doesn't. Right after the car is
 *    switched off it often reads 2 with the fan and A/C still shown for tens of seconds:
 *    most likely the evaporator drying (the fan alone, no compressor), so 2 is off;
 *  - live climate and electronics power, the inputs of its own consumption screen (EV app,
 *    CAN DB generation < 2): HEV PWR_E_COMPRESSOR (0x2a) and PWR_OTHER_ECU (0x24), 10 W per
 *    unit (the screen shows raw / 100 kW). Parked at 28 C: 0 with the climate off, 270-450 W
 *    at 23 C auto, 960 W at LO with fan 9 while the screen read Climate 0.96 kW and
 *    Electronics 0.52 kW (23-52: about 230 W plus the blower);
 *  - preconditioning as on E-GMP (the mod's own setting): its framework has the battery
 *    conditioning calls and the 260430 and 260902 maps have their points; HMG-API's
 *    `conditioning` guards apply as on every car (warm limit 20 C, and a stop when the
 *    car's indicator doesn't come on).
 * The 42 kWh pack is an estimate from the 51.4 until someone logs one: the curve
 * keeps its C-rate (each power x the pack's 0x35 size / 51400; the 8.1 tables then
 * take the same minutes per percent), the usable energy the same share of the pack;
 * the mass is the 51.4's.
 */
final class CarProfile {
    /** model code, null for EGMP */
    final String model;
    /** 4.1: max DC power, W charger-side, at curveWh (energies of the CAPACITY_WH reference pack, read as SOC) */
    final int[] curveWh, curveW;
    /** DC charge efficiency (battery-side / charger-side) */
    final double chargeEta;
    /** Tesla Supercharger rows charge at a flat SUPERCHARGER_FLAT_W (an 800 V pack's boost converter) */
    final boolean boost;
    /** 1.2 mass, kg; 0: the template's */
    final int massKg;
    /** 1.9 peak motor power, W, for the reference pack and a smaller one; 0: by trim (EvModelSender.motorW) */
    final int motorW, motorSmallW;
    /** Wh per HEV BMS_EVENERGYCAPA (0x35) unit */
    final int packWhPerUnit;
    /** nominal pack sizes (Wh) the model fits */
    final int packMinWh, packMaxWh;
    /** the nominal pack (Wh) the curve and capacityWh are for; 0: E-GMP (only capacity scales it) */
    final int nominalWh;
    /** usable energy (Wh) until it's learned */
    final int capacityWh;
    /** the car's battery % when the usable energy reaches 0 */
    final float zeroPct;
    /** the range from HEV ADDED_DIST_DATC_OFF (0x26), not the navigation battery packet */
    final boolean hevRange;
    /** the EV connectors Android Auto is told, null: mod.json's */
    final int[] connectors;
    /** the mod's battery preconditioning may run (the "preconditioning" setting) */
    final boolean precond;
    /** hvac_status from the climate control's state (EvModelSender.hvacFromClimate), not HEV 0x4f */
    final boolean climateState;
    /** the winter add-on's aux drain (block 6, HMG-API build) from HEV 0x2a + 0x24 x 10 W (EvModelSender.screenAuxW) */
    final boolean screenPower;

    private CarProfile(String model, int[] curveWh, int[] curveW, double chargeEta, boolean boost, int massKg,
            int motorW, int motorSmallW, int packWhPerUnit, int packMinWh, int packMaxWh, int nominalWh,
            int capacityWh, float zeroPct, boolean hevRange, int[] connectors, boolean precond,
            boolean climateState, boolean screenPower) {
        this.model = model;
        this.curveWh = curveWh;
        this.curveW = curveW;
        this.chargeEta = chargeEta;
        this.boost = boost;
        this.massKg = massKg;
        this.motorW = motorW;
        this.motorSmallW = motorSmallW;
        this.packWhPerUnit = packWhPerUnit;
        this.packMinWh = packMinWh;
        this.packMaxWh = packMaxWh;
        this.nominalWh = nominalWh;
        this.capacityWh = capacityWh;
        this.zeroPct = zeroPct;
        this.hevRange = hevRange;
        this.connectors = connectors;
        this.precond = precond;
        this.climateState = climateState;
        this.screenPower = screenPower;
    }

    /** E-GMP's 58 to 84 kWh packs with room either side; any car without a profile */
    static final CarProfile EGMP = new CarProfile(null, EvModelTemplate.CURVE_WH, EvModelTemplate.CURVE_W,
            EvModelTemplate.CHARGE_ETA, true, 0, 0, 0, 2, 50000, 90000, 0, EvModelTemplate.CAPACITY_WH,
            EvModelTemplate.ENERGY_ZERO_PCT, false, null, true, false, false);

    /** CCS2 and Type 2 (Android Auto's EvConnectorType 5 and 2) */
    static final int[] CCS2_TYPE2 = { 5, 2 };

    static final CarProfile CRETA = new CarProfile("SU2IEV",
            // SOC   0      8      58     65     70     75     80     85     90     95     100 %
            new int[] { 0, 6192, 44892, 50310, 54180, 58050, 61920, 65790, 69660, 73530, 77400 },
            new int[] { 46000, 62000, 66000, 56000, 44000, 27000, 21000, 19000, 15000, 10000, 6500 },
            0.875, false, 1727, 126000, 99000, 1, 38000, 56000, 51400, 47000, 1f, true, CCS2_TYPE2, true, true, true);

    static final CarProfile[] ALL = { CRETA };

    private static volatile CarProfile sCurrent = EGMP;
    /** the car's nominal pack / the profile's (nominalWh), from 0x35; 1 until read */
    private static volatile float sPack = 1f;

    /** The profile for this product id (ro.build.product), EGMP if none. */
    static CarProfile forProduct(String product) {
        if (product == null) {
            return EGMP;
        }
        int dot = product.indexOf('.');
        String code = dot < 0 ? product : product.substring(0, dot);
        for (CarProfile p : ALL) {
            if (p.model.equals(code)) {
                return p;
            }
        }
        return EGMP;
    }

    /** This car's profile, for the rest of the process. */
    static CarProfile select(String product) {
        CarProfile p = forProduct(product);
        sCurrent = p;
        sPack = 1f;
        return p;
    }

    static CarProfile current() {
        return sCurrent;
    }

    /** the car's nominal pack (Wh, from 0x35); scales the curve, capacity and motor of a profile made for one pack */
    static void setNominalWh(int wh) {
        CarProfile p = sCurrent;
        if (p.nominalWh > 0 && wh >= p.packMinWh && wh <= p.packMaxWh) {
            sPack = (float) wh / p.nominalWh;
        }
    }

    static float packScale() {
        return sPack;
    }

    boolean own() {
        return model != null;
    }

    /** The 4.1 powers (W) for this car's pack: the same C-rate on a smaller one. */
    float[] curve() {
        float k = nominalWh > 0 ? sPack : 1f;
        float[] c = new float[curveW.length];
        for (int i = 0; i < c.length; i++) {
            c[i] = curveW[i] * k;
        }
        return c;
    }

    /** usable energy (Wh) until learned */
    int capacity() {
        return nominalWh > 0 ? Math.round(capacityWh * sPack / 100f) * 100 : capacityWh;
    }

    /** 1.9 for this pack, 0: by trim */
    int motor() {
        return motorW <= 0 ? 0 : nominalWh > 0 && sPack < 0.9f ? motorSmallW : motorW;
    }

    String describe() {
        if (!own()) {
            return "E-GMP";
        }
        return model + " (pack " + (nominalWh > 0 ? Math.round(nominalWh * sPack / 100f) / 10f + " kWh" : "?")
                + ", DC peak " + Math.round(max(curve()) / 1000f) + " kW, eta " + chargeEta + ")";
    }

    static float max(float[] c) {
        float m = 0;
        for (float v : c) {
            m = Math.max(m, v);
        }
        return m;
    }
}
