# Agent workflow contracts
Every workflow needs a bounded user goal, visible plan, validated tool arguments, checkpoints, explicit approval for consequential side effects, cancellation/recovery and an honest completion report.

Never claim success until the platform adapter confirms it. After process death, resume only from a safe checkpoint; never automatically replay non-idempotent actions.
