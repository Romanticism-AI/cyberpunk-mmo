# CI recovery and canonical development — 2026-12-02

## Confirmed infrastructure symptoms

Repository: Romanticism-AI/cyberpunk-mmo, private. Run 46942915321 (e11a162) started 18:40:36 UTC. Job 143682367559 validate started 18:40:37, completed 18:40:40, conclusion failure, runner_name empty, steps []. There was no checkout, compilation or game test. Earlier run 46936595646, job 143659778219, returned BlobNotFound on log retrieval. Runs on 7a04000 and b832036 also failed. These data do not identify a billing cause conclusively. Connector denies check-run annotations and actions permissions endpoints; billing/admin settings are unavailable. No spending change authorized.

Reference: https://docs.github.com/en/actions/how-tos/troubleshoot-workflows ; https://docs.github.com/en/actions/concepts/billing-and-usage .

## Changes made

1. A minimal workflow CI runner diagnostic runs one shell step without checkout, Gradle or dependencies. It runs on initial main integration and supports workflow_dispatch. Expected line ND_RUNNER_READY. If it also fails with zero steps, inspect the run Summary > Annotations in browser and account Billing and licensing > Usage / Budgets and alerts, then repository Settings > Actions > General. Do not enable a paid budget without the owner.
2. Restrict baseline/FramedBlocks and TaCZ workflows to main pushes with relevant paths, PRs targeting main and manual dispatch. Avoid triggering every legacy-branch edit and duplicate push/PR cycles. Keep full tests and artifact uploads.
3. Java independent suites share one manifest: 30 source files, 10 mains. Linux and Windows use the same Python driver. Gradle check runs all 10 Java mains, not just RulesTest. Fresh temporary classes avoid stale-bytecode green.
4. Mandatory markers: 108 common, FramedBlocks expected mod, four TaCZ-only markers in addition to all common. Preserve both previous baseline lists and all previous TaCZ markers. Exact token verification rejects prefix lookalikes and missing logs. A Gradle failure still fails before marker validation.
5. Tests of the new CI tooling actually executed locally: five Python marker-policy tests passed; Java 21 synthetic one-suite runner succeeded, unlisted test and failing Java suite rejected. Three copied Python files matched Git blob hashes. Verified all 30 manifest paths exist in remote tree and all 10 standalone test sources are included. This does not mean the project's 10 Java suites or NeoForge were re-executed this session.

## Recovery steps for owner (no payment required for diagnosis)

- Actions > CI runner diagnostic > latest run > Summary > Annotations. Record exact text, not just failure icon.
- If quota/budget: inspect billing usage and budget limits before spending. If policy: check Actions settings and allowed runners. If allocation persists despite available quota/policy, contact GitHub Support with run ID and runner/steps metadata. A trusted local runner is an optional later alternative, not configured here.
- Once smoke passes, run canonical NeoForge validation from main. Fix first actual failing step; run again. For TaCZ, run manual dispatch with client_smoke true to exercise UI and private pack staging. Do not consider the official branch stable until compile, headless and client evidence are obtained.
- Local fallback: in a cloned main, JDK 21 and Python 3.11+, run `python tools/run_core_tests.py`, then `bash gradle-local.sh build runGameTestServer --stacktrace` or Windows PowerShell wrapper. Requires network first run, no payment change. See evidence/ci-recovery-2026-12-02.txt.

## Post-consolidation audit
The industrial Java suite was independently recompiled and executed locally against six files whose Git hashes match main: PASS 202248 assertions. Four previously omitted literal markers (territory lifecycle, starter lease, backpack storage, faction affinity) are now mandatory, raising the common count to 112. Reviewed old profession fixtures in sewer/agriculture, trade, cleanup, clinic, mechanic, starter housing and faction tests, replacing obsolete thresholds with current state. Updated RPG progress display to nonlinear character XP. Basic clinical accreditation now unlocks basic treatment at R1 after both distinct donations; requiring R2 before repeatable clinical XP created a circular dependency. Advanced implants retain higher-rank talent gates. NeoForge changes and GameTests still require execution; no claim of a successful CI run.

## Second recovery attempt: independent runner route

The minimal hosted job run 46948047799 failed in two seconds with runner_name empty, steps [] and BlobNotFound on log retrieval (job 143701621776). A retry was accepted by GitHub but attempt 2 returned failure. This establishes that the hosted execution problem is independent of Minecraft/Gradle. Exact billing or policy reason remains unavailable; no payment change made.

The local sandbox had OpenJDK/javac 21.0.12.1, no installed Gradle and no Gradle cache; git ls-remote and curl to Gradle distribution endpoint failed with DNS resolution errors. Eighteen exact Java sources were reconstructed from main 4248c7e, matched against Git blob SHA-1 and compiled together. Six actual suites passed 550303 assertions (see evidence). This is not a full project build.

New tools/validate_local.py runs a clean checkout at an exact SHA. On Windows run `py -3 tools/validate_local.py --scope headless`; on Linux run `python3 tools/validate_local.py --scope headless`. Requires Git, Java 21, Python 3.11+, internet for uncached dependencies. Uses installed Gradle or the existing version-pinned bootstrap. Use a fresh disposable checkout. Evidence directory ci-evidence/local-<SHA>-<unique>/ contains individual logs and summary.json, stops on first failure and never claims client/multiplayer validation. Scope core executes all independent Java and Python suites only. No credentials or production worlds needed.

Optional alternative: repository Settings > Actions > Runners > New self-hosted runner. Register a dedicated isolated Linux VM with label nd-ci, JDK 21, Python 3.11+, Git, Bash/curl/unzip and internet. Do not register the user's personal machine as a general-purpose runner; use a disposable trusted VM without personal files/secrets, restricted to this private repo. The manual isolated workflow only runs on main via workflow_dispatch, never on PR or push. No runner registered or provisioned in this session. Do not enable new costs or expose repository publicly. GitHub documents free self-hosted usage: https://docs.github.com/en/actions/concepts/billing-and-usage . The operator remains responsible for machine costs and security.

Four local-driver tests ran successfully in the sandbox using real subprocesses and temporary directories; fixture verification covers failed process, absent executable, success, scope/marker ordering. These are tests of the validation driver, not NeoForge. No stable label until actual headless, client and multiplayer evidence exists.

## Cuota gratuita confirmada y política vigente (2026-12-06)
El propietario confirmó que la cuota de GitHub Actions se agotó y el presupuesto adicional es cero. No aumentarlo. Se descarta CircleCI por su cuota de cómputo y se retira su configuración, publicador específico y guía de integración. Se conserva el issue #26 como registro de QA sin autorización automática de escritura. Los workflows de compilación y TaCZ permanecen manuales. El validador independiente conserva los ámbitos core, baseline y headless; requiere un checkout limpio, Java 21, Python 3.11+ y conexión para resolver dependencias. No instalar servicios en el PC personal sin aprobación.

Oracle Cloud descartado por requisito de verificación bancaria. Política vigente: [QA_RECOVERY.md](QA_RECOVERY.md). No contratar servicios ni modificar presupuesto. GitHub se mantiene manual salvo opt-in de ND_AUTO_QA y marcas explícitas; primera ejecución del nuevo flujo pendiente.