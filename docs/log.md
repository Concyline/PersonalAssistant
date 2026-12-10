# Histórico do bundle

## 2026-12-10

* **Creation**: Criado o bundle OKF v0.3 da raiz do workspace em `docs/`, com índice (`AGENTS.md`), produto (visão e escopo), arquitetura (visão geral integrada, componentes e convenções OKF entre bundles), operação (mapa do repositório e commits) e referência (glossário e questões abertas). A raiz não tinha documentação: os dois subprojetos já tinham bundles próprios (ZaIA em `knowledge/`, v0.2; PersonalAssistantApp em `docs/`, v0.3), que este bundle referencia sem duplicar.
* **Creation**: Criados `README.md` e `AGENTS.md` na raiz do workspace como roteadores para pessoas e agentes, apontando para o bundle certo por área.
* **Audit**: Conferidos frontmatter e links dos dois bundles existentes (links íntegros nas convenções de cada um: absolutos na raiz do bundle na ZaIA v0.2, relativos no PersonalAssistantApp v0.3). Nenhum conceito foi migrado de versão; a divergência v0.2/v0.3 ficou registrada como questão aberta.
* **Fix**: Corrigidos caminhos quebrados na documentação do PersonalAssistantApp (`ZaIA/agent/channels/android.ts` em vez de `PersonalAssistant/...`, e o `cd` do README) e registrados no log daquele bundle. Nada de código foi alterado; a alteração não commitada preexistente em `ZaIA/agent/channels/android.ts` foi preservada.
