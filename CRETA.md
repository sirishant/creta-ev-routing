> Earlier integration notes. See [the current Creta snapshot](CRETA-260902.md) for the active version.

# Creta Electric India on HMG-API 2.0

This source branch tracks the standalone Android Auto variant 0.9.0-creta.5 for SU2IEV India 260902. The module loaded on the car. Broader cross-model validation remains open.

Based on Open-HMG/projection-ev-routing release/1.0 at 958634e. The history includes [#50](https://github.com/Open-HMG/projection-ev-routing/pull/50) for cars below CAN database generation 2 and [#57](https://github.com/Open-HMG/projection-ev-routing/pull/57) for sensor shutdown. Additional changes cover learned capacity, CCS2 and Type 2 reporting, asynchronous drive-mode reads and USB offload.

The offloader cooperates with Drive Log 1.2.10 on idle detection and eject. Its host tests use mock mounts. A successful script run alone cannot establish that a real drive was cleanly unmounted.

Run from the repository root with `sh hmgapi-mod/test/offload-test.sh` and `sh hmgapi-mod/test/eject-test.sh`. The standalone build rewrites the module ID and generates variant-specific settings with `hmgapi-mod/variants.py`.
