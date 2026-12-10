// Mantém apenas a delegação para subagentes; as tools padrão do eve estão
// desligadas em agent/agent.ts. Sem este arquivo, `defaultTools: false`
// também removeria o tool `agent`.
export { default } from "eve/tools/agent";
