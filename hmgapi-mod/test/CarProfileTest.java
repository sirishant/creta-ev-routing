package com.google.android.projection.protocol;

/** CarProfile: a car the E-GMP model wasn't made for (the Creta), and E-GMP left as it was. */
public final class CarProfileTest {
    static int fail;

    static void check(String what, boolean ok) {
        System.out.println((ok ? "ok    " : "FAIL  ") + what);
        if (!ok) fail = 1;
    }

    static int varint(byte[] b, int off, int width) {
        int v = 0;
        for (int i = 0; i < width; i++) {
            v |= (b[off + i] & 0x7f) << (7 * i);
        }
        return v;
    }

    static final String CRETA = "SU2IEV.IND.0000.V102.001.260902", IONIQ5 = "NEEV.USA.0000.V015.012.260507";

    /** minutes from fromPct to toPct on a charger row, for a usable capacity (the 8.1 table, scaled as the sender does) */
    static double minutes(int chargerW, int fromPct, int toPct, int capWh) {
        int[] sec = ChargeCurve.tableSeconds(ChargeCurve.model());
        int row = java.util.Arrays.binarySearch(negate(EvModelTemplate.CHARGERS_W), -chargerW);
        int n = EvModelTemplate.HEADROOM_STEPS.length;
        int from = idx((100 - fromPct) * 2), to = idx((100 - toPct) * 2);
        return (sec[row * n + from] - sec[row * n + to]) * (double) capWh / EvModelTemplate.CAPACITY_WH / 60;
    }

    static int idx(int cells) {
        int[] h = EvModelTemplate.HEADROOM_STEPS;
        for (int i = 0; i < h.length; i++) {
            if (h[i] == cells) return i;
        }
        throw new IllegalArgumentException("no headroom " + cells);
    }

    static int[] negate(int[] a) {
        int[] o = new int[a.length];
        for (int i = 0; i < a.length; i++) o[i] = -a[i];
        return o;
    }

    public static void main(String[] a) {
        byte[] tmpl = java.util.Base64.getMimeDecoder().decode(EvModelTemplate.TEMPLATE_B64);

        // which cars
        check("the Creta by model code", CarProfile.forProduct(CRETA) == CarProfile.CRETA);
        check("E-GMP: none of its own", CarProfile.forProduct(IONIQ5) == CarProfile.EGMP
                && CarProfile.forProduct("CVEV.USA.0000.V015.012.260507") == CarProfile.EGMP);
        check("another EV (Kona): E-GMP's as before", CarProfile.forProduct("OSEV.USA.0000.V015.012.260507") == CarProfile.EGMP);
        check("a code that only starts the same: no", CarProfile.forProduct("SU2IEVX.IND") == CarProfile.EGMP);
        check("unknown: E-GMP", CarProfile.forProduct(null) == CarProfile.EGMP && CarProfile.forProduct("") == CarProfile.EGMP);

        // E-GMP unchanged
        CarProfile.select(IONIQ5);
        float[] m = ChargeCurve.model();
        boolean same = m.length == EvModelTemplate.CURVE_W.length;
        for (int i = 0; same && i < m.length; i++) same = m[i] == EvModelTemplate.CURVE_W[i];
        check("E-GMP: the template's curve", same);
        check("E-GMP: the template's seconds", java.util.Arrays.equals(ChargeCurve.tableSeconds(m), EvModelTemplate.TIME_S));
        byte[] e = EvModelSender.scaleTemplate(tmpl, 62900, null);
        check("E-GMP: mass and max rate as the template's", varint(e, EvModelTemplate.MASS_OFFSET, 2) == 2200
                && varint(e, EvModelTemplate.MAX_RATE_OFFSET, 3) == 235000);
        check("E-GMP: a Supercharger row is the boost converter's flat power",
                ChargeCurve.chargerPower(m, 250000, 10000) == EvModelTemplate.SUPERCHARGER_FLAT_W);
        check("E-GMP: connectors from mod.json, preconditioning allowed",
                CarProfile.EGMP.connectors == null && HmgApiEntry.precondOn());
        check("E-GMP: battery % zero at 2.3", SocCurve.zeroPct() == 2.3f);

        // the Creta's curve fits the template's 4.1 slots
        CarProfile c = CarProfile.CRETA;
        check("curve: one power per 4.1 point", c.curveW.length == EvModelTemplate.POWER_OFFSETS.length
                && c.curveWh.length == c.curveW.length);
        boolean up = c.curveWh[0] == 0 && c.curveWh[c.curveWh.length - 1] == EvModelTemplate.CAPACITY_WH;
        for (int i = 1; i < c.curveWh.length; i++) up &= c.curveWh[i] > c.curveWh[i - 1];
        check("curve: 0 to the reference pack, rising", up);
        boolean first = true;
        for (int i = 0; i < EvModelTemplate.CURVE_WH.length; i++) first &= EvModelTemplate.AXIS_WH[i] == EvModelTemplate.CURVE_WH[i];
        check("4.1's energies are AXIS_WH's first", first);
        check("mass fits 2 bytes", c.massKg >= 128 && c.massKg < 1 << 14);

        CarProfile.select(CRETA);
        check("the Creta's 4.1 powers", java.util.Arrays.equals(ChargeCurve.model(), new float[] {
                46000, 62000, 66000, 56000, 44000, 27000, 21000, 19000, 15000, 10000, 6500 }));
        byte[] s = EvModelSender.scaleTemplate(tmpl, 47000, null);
        boolean powers = true, axis = true;
        for (int i = 0; i < c.curveW.length; i++) {
            powers &= varint(s, EvModelTemplate.POWER_OFFSETS[i], EvModelTemplate.SCALE_WIDTH) == c.curveW[i];
            long want = (c.curveWh[i] * 47000L + EvModelTemplate.CAPACITY_WH / 2) / EvModelTemplate.CAPACITY_WH;
            axis &= varint(s, EvModelTemplate.AXIS_OFFSETS[i], EvModelTemplate.SCALE_WIDTH) == want;
        }
        check("sent: the Creta's powers in 4.1", powers);
        check("sent: its SOC points, scaled to 47 kWh", axis);
        check("sent: 1.10 its 66 kW peak", varint(s, EvModelTemplate.MAX_RATE_OFFSET, 3) == 66000);
        check("sent: 1.2 its 1727 kg", varint(s, EvModelTemplate.MASS_OFFSET, 2) == 1727);
        check("the template itself untouched", varint(tmpl, EvModelTemplate.MASS_OFFSET, 2) == 2200);
        double t = minutes(150000, 10, 80, 47000);
        check("10-80 % at a 150 kW charger: " + Math.round(t * 10) / 10.0 + " min (curve 42.5)", t > 41 && t < 44);
        double t50 = minutes(50000, 10, 80, 47000);
        check("... at 50 kW: " + Math.round(t50 * 10) / 10.0 + " min (curve 50.2)", t50 > 48.5 && t50 < 52);
        check("no boost converter: a 250 kW Supercharger row is the car's curve",
                ChargeCurve.chargerPower(ChargeCurve.model(), 250000, 10000) == ChargeCurve.power(ChargeCurve.model(), 10000)
                && minutes(250000, 10, 80, 47000) == minutes(260000, 10, 80, 47000));
        check("charge efficiency 0.875", ChargeCurve.eta(150000) == 0.875 && ChargeCurve.eta(10900) == EvModelTemplate.AC_ETA);
        check("motor 126 kW: the front motor's energy doesn't make it AWD", EvModelSender.motorW(5000, 47000) == 126000);
        check("connectors CCS2 and Type 2", java.util.Arrays.equals(c.connectors, new int[] { 5, 2 }));
        check("preconditioning stays off", !HmgApiEntry.precondOn());
        check("battery % zero at 1", SocCurve.zeroPct() == 1f);
        check("capacity until learned: 47 kWh", EvModelSender.capacityWh() == 47000);

        // pack size: 0x35 in 1 Wh
        EvCar.cacheHev(0x19, 110);
        EvCar.cacheHev(0x35, 51400);
        check("51.4 kWh (51400): fits", EvCar.notAnEvWeFit() == null && CarProfile.packScale() == 1f);
        EvCar.cacheHev(0x35, 42000);
        check("42 kWh: fits", EvCar.notAnEvWeFit() == null);
        float k = 42000f / 51400f;
        check("42 kWh: the same C-rate", Math.abs(ChargeCurve.model()[2] - 66000 * k) < 1
                && Math.abs(CarProfile.max(ChargeCurve.model()) - 66000 * k) < 1);
        check("42 kWh: the same minutes per percent", Math.abs(minutes(150000, 10, 80, Math.round(47000 * k)) - t) < 0.3);
        check("42 kWh: 99 kW motor, 38.4 kWh until learned", EvModelSender.motorW(0, 38400) == 99000
                && EvModelSender.capacityWh() == 38400);
        EvCar.cacheHev(0x35, 64000);
        String why = EvCar.notAnEvWeFit();
        check("64 kWh on a Creta: off (" + why + ")", "pack 64.0 kWh nominal, the model is for 38-56 kWh".equals(why));
        CarProfile.select(IONIQ5);
        EvCar.cacheHev(0x35, 51400);
        why = EvCar.notAnEvWeFit();
        check("51400 on E-GMP is still 102.8 kWh (" + why + ")", "pack 102.8 kWh nominal, the model is for 50-90 kWh".equals(why));
        EvCar.cacheHev(0x35, 38700);
        check("E-GMP 77.4 kWh: fits, no pack scale", EvCar.notAnEvWeFit() == null && CarProfile.packScale() == 1f);

        // range: HEV ADDED_DIST_DATC_OFF bits 8-23 (values from the Creta's logs)
        check("0x26 37641: 147 km", EvCar.hevRangeKm(37641, 0) == 147);
        check("0x26 55820: 218 km", EvCar.hevRangeKm(55820, 0) == 218);
        check("bits 0-7 (climate-off extra) left out", EvCar.hevRangeKm((300 << 8) | 25, 0) == 300);
        check("hidden (DISPLAY_DTE_OFF 1): unknown", EvCar.hevRangeKm(37641, 1) == -1);
        check("0, unread or over 1000 km: unknown", EvCar.hevRangeKm(0, 0) == -1 && EvCar.hevRangeKm(-1, -1) == -1
                && EvCar.hevRangeKm(1001 << 8, 0) == -1);
        CarProfile.select(CRETA);
        EvCar.cacheHev(0x26, 55820);
        EvCar.cacheHev(0x27, 0);
        check("the Creta's range from 0x26", EvCar.rangeKm(60000) == 218);
        CarProfile.select(IONIQ5);
        check("E-GMP's from the navigation packet (none here)", EvCar.rangeKm(60000) == -1);

        // climate power not sent (0xffff): unknown, not 1.3 MW
        EvModelSender.resetHvac();
        check("hvac: 0xffff is unknown", EvModelSender.hvacStep(0xffff, 0) == EvModelSender.HVAC_UNKNOWN);

        // climate on/off from the climate control's state (OpSts, A/C, fan), as logged on the Creta
        float n = Float.NaN;
        check("climate state: the Creta's, not E-GMP's", CarProfile.CRETA.climateState && !CarProfile.EGMP.climateState);
        check("running, A/C on: on", EvModelSender.hvacFromClimate(1, 1, 3) == EvModelSender.HVAC_ON
                && EvModelSender.hvacFromClimate(1, 1, 0) == EvModelSender.HVAC_ON);
        check("stopped: off, even with the fan drying the evaporator after switch-off", EvModelSender.hvacFromClimate(2, 0, 0) == EvModelSender.HVAC_OFF
                && EvModelSender.hvacFromClimate(2, 1, 3) == EvModelSender.HVAC_OFF);
        check("running, A/C and fan off: off", EvModelSender.hvacFromClimate(1, 0, 0) == EvModelSender.HVAC_OFF);
        check("running, A/C off, fan on (fan or heater): unknown", EvModelSender.hvacFromClimate(1, 0, 3) == EvModelSender.HVAC_UNKNOWN);
        check("not read, or OpSts 0: unknown", EvModelSender.hvacFromClimate(n, n, n) == EvModelSender.HVAC_UNKNOWN
                && EvModelSender.hvacFromClimate(0, 0, 0) == EvModelSender.HVAC_UNKNOWN
                && EvModelSender.hvacFromClimate(1, n, 3) == EvModelSender.HVAC_UNKNOWN);
        EvModelSender.resetHvac();
        check("held as before: first state at once, a change after the hold",
                EvModelSender.hvacHold(EvModelSender.hvacFromClimate(1, 1, 3), 0) == EvModelSender.HVAC_ON
                && EvModelSender.hvacHold(EvModelSender.hvacFromClimate(2, 1, 3), 1000) == EvModelSender.HVAC_ON
                && EvModelSender.hvacHold(EvModelSender.hvacFromClimate(2, 1, 3), 1000 + EvModelSender.HVAC_HOLD_MS) == EvModelSender.HVAC_OFF);
        EvModelSender.resetHvac();
        EvCar.cacheHev(0x4f, 0xffff);
        EvCar.cacheHev(0x43, 0xffff);
        check("aux drain: neither sent, unknown", EvModelSender.auxDrainRawW() == -1);
        EvCar.cacheHev(0x43, 0);
        check("aux drain: climate not sent counts as none", EvModelSender.auxDrainRawW() == 0);

        // live drain from the consumption screen's inputs (the Creta, parked at 28 C, 4 Dec)
        check("screen power: the Creta's, not E-GMP's", CarProfile.CRETA.screenPower && !CarProfile.EGMP.screenPower);
        check("screen power: LO, fan 9 is 0.96 + 0.52 kW, as the screen showed", EvModelSender.screenAuxW(96, 52) == 1480);
        check("screen power: climate off is the electronics alone", EvModelSender.screenAuxW(0, 23) == 230);
        check("screen power: unknown unless both are read", EvModelSender.screenAuxW(-1, 23) == -1
                && EvModelSender.screenAuxW(96, 0xffff) == -1 && EvModelSender.screenAuxW(0xffff, 23) == -1);
        CarProfile.select(CRETA);
        EvCar.cacheHev(0x2a, 45);
        EvCar.cacheHev(0x24, 32);
        check("aux drain: the Creta's from 0x2a + 0x24, not 0x4f", EvModelSender.auxDrainRawW() == 770);
        EvModelSender.resetAux();
        check("aux drain: nothing sent before a reading", !EvModelSender.auxKnown()
                && EvModelSender.auxStep(-1, 0) == 0 && !EvModelSender.auxKnown());
        check("aux drain: the first reading at once", EvModelSender.auxStep(230, 0) == 200 && EvModelSender.auxKnown());
        check("aux drain: A/C at 23 C auto (770 W) waits for the hold", EvModelSender.auxStep(770, 5000) == 200
                && EvModelSender.auxStep(770, 5000 + EvModelSender.AUX_HOLD_MS) == 800);
        check("aux drain: LO, fan 9 (1480 W) after the hold", EvModelSender.auxStep(1480, 70000) == 800
                && EvModelSender.auxStep(1480, 70000 + EvModelSender.AUX_HOLD_MS) == 1500);
        byte[] mm = {(byte) 0x80, 0x03, (byte) 0xba, 0x01, (byte) 0x82, 0x00, 0x0a, 0x00};
        byte[] w = EvModelSender.withAux(mm, 1500);
        check("block 6 alone: appended, length rewritten", w.length == mm.length + 10
                && (w[4] & 0x7f | (w[5] << 7)) == w.length - 6);
        check("block 6 alone: field 6 {1: 0 s, 3: {1: 1500 W}}", w[8] == 0x32 && w[9] == 8 && w[10] == 8 && w[11] == 0
                && w[12] == 0x1a && w[13] == 4 && w[14] == 8
                && ((w[15] & 0x7f) | (w[16] & 0x7f) << 7 | (w[17] & 0x7f) << 14) == 1500);
        CarProfile.select(IONIQ5);
        EvModelSender.resetAux();

        System.out.println(fail == 0 ? "car profile: all ok" : "car profile: FAILED");
        if (fail != 0) System.exit(1);
    }
}
