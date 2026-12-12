# Model artifact policy

No weights are included. For approved runs use a private directory per run. Write unique temporary checkpoints, validate loading and checksum, then atomically rename within the same filesystem. Keep best and latest separately without overwriting earlier runs. Include epoch, batch cursor, model, optimizer, scheduler, scaler, sampler and RNG states, configuration, vocabulary, dataset fingerprint, dependency lock and Git revision. Test uninterrupted versus resumed updates. Never deserialize untrusted checkpoints. Verify redistribution rights independently.
