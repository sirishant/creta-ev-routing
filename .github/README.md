# EV routing for Android Auto: Creta Electric

Google Maps EV routing on the **Hyundai Creta Electric (India, `SU2IEV`)** through Android
Auto: battery level, arrival charge, charging stops and the car's DC charging curve.

This is a downstream build of [Open-HMG/projection-ev-routing](https://github.com/Open-HMG/projection-ev-routing)
(`egmp-aa-ev`), which is made for Hyundai's and Kia's E-GMP cars. The energy model, Android Auto
integration, learning and logging all come from there. This fork adds what the Creta does
differently and follows upstream's releases. The upstream README is [here](../README.md).

It is an [HMG-API](https://github.com/Open-HMG/HMG-API) mod with the same id as upstream's,
`egmp-aa-ev`, signed with this fork's own key. HMG-API only updates a mod with packages
signed by the key it was installed with, so remove the upstream build before installing
this one, and the other way round.

## What's different on the Creta

All of it is in one place, [`CarProfile`](../gpm-ev/src/com/google/android/projection/protocol/CarProfile.java),
and applies only when the car reports the Creta's model code. Measured on a 51.4 kWh car:

- **Battery:** the pack size in 1 Wh steps (the BMS answers 51400), about 47 kWh usable.
- **DC charging:** 62–66 kW from 8 % to 58 %, then down to about 21 kW at 80 % (fitted to seven
  sessions), charge efficiency 0.875. CCS2 and Type 2.
- **Range:** the range the cluster shows. The Creta doesn't send the E-GMP range signal.
- **Road load and mass:** fitted from the car's own drive logs. 1727 kg.
- **Climate:** the Creta doesn't send E-GMP's climate power signal. Instead:
  - on/off comes from the climate control's own state;
  - the live power is the same two values the car's consumption screen adds up, climate
    (A/C compressor) and electronics, 10 W per unit. This was checked against the screen:
    Climate 0.96 kW and Electronics 0.52 kW at LO with fan 9. Maps gets it the way upstream
    sends live power, with the "Winter model for Maps (test)" setting.
- **Preconditioning:** left to the car, so the mod's own stays off.
- **The 42 kWh pack:** the same curve at the same C-rate. It's an estimate until someone logs one.
- **Logging:** the EV log also records the consumption screen's inputs (motor, compressor,
  electronics, battery cooling).

## Status

Tested on one 51.4 kWh car, software 260902, with HMG-API 1.1.0:

- **Works:** the profile loads. Maps shows the battery level and arrival charge on a route.
  Climate on/off reaches Maps.
- **Not seen yet:**
  - how accurate the arrival charge is on a long route;
  - charging-stop planning;
  - the standalone package (the test car runs the full one with a Wireless build);
  - a 42 kWh car.

Reports, especially logs from a 42 kWh car, are welcome in this repo's issues.

## Installing

1. Install [HMG-API](https://github.com/Open-HMG/HMG-API) 1.1.0 or newer.
2. Download a package from this repo's Releases and install it like any HMG-API mod:
   - **`egmp-aa-ev-standalone-…zip`** for wired Android Auto, or the car's own wireless
     Android Auto;
   - **`egmp-aa-ev-…zip`** with the Wireless CarPlay + Android Auto mod, once that mod
     supports the Creta (pending upstream).

The packages are signed with this fork's key, so HMG-API shows its author as not yet trusted.

For logs, make a folder named `egmp-aa-ev-logs` on a USB drive and keep the drive plugged
in. Each drive writes a CSV there.

## Branches

- `creta` (default): upstream's `release/1.0` plus the Creta commits.
- `main`: upstream's `main`.
- Upstream is merged into `creta` with each upstream release. Changes that help every car go
  upstream as pull requests.

## Credits and licence

The energy model, Android Auto integration and everything else come from willemcvu and
AwsomeFox's project and its contributors. Creta measurements and changes are by sirishant.
AGPL-3.0, like upstream ([LICENSE](../LICENSE)).
