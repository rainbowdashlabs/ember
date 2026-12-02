# Continuous integration

Every pull request runs the `Verify` workflow (`.github/workflows/verify.yml`). It takes about 20 minutes. To have a branch checked before it is ready, open the pull request as a draft.

| Job | Checks |
|---|---|
| Backend build | Compiles, formatting, the null analysis, javadoc |
| Backend tests | The five suites in parallel |
| Coverage | The three coverage gates |
| Frontend build | Linters and the production build |
| Frontend tests | Unit tests with coverage thresholds |
| End to end | The story groups in parallel against a fresh stack |
| Repository rules | Migrations on main unchanged, at most one new patch, version and migration order |
| Docker | The production images build |

Failed backend test classes and stories get one rerun; something that only passes on the rerun is reported as flaky.

To reproduce a job locally, use the same toolchain command: `be-suite <suite>`, `be-coverage`, `fe-lint`, `fe-coverage`, `fe-e2e-group <group>`, `ci-migration-order`.
