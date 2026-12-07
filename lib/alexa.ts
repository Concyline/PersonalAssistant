import { createVerify, X509Certificate } from "node:crypto";
import { rootCertificates } from "node:tls";

const CERT_HOST = "echo-api.amazon.com";
const MAX_CERT_BYTES = 64 * 1024;
const CERT_CACHE_TTL_MS = 60 * 60 * 1000;
const MAX_REQUEST_AGE_MS = 150_000;

export interface AlexaEnvelope {
  version?: string;
  request: {
    type: string;
    requestId?: string;
    timestamp: string;
    intent?: {
      name: string;
      slots?: Record<string, { name?: string; value?: string }>;
    };
  };
  session?: {
    user?: { userId?: string };
  };
  context?: {
    System?: {
      application?: { applicationId?: string };
      user?: { userId?: string };
    };
  };
}

export interface AlexaSpeech {
  version: "1.0";
  response: {
    outputSpeech: { type: "PlainText"; text: string };
    reprompt?: { outputSpeech: { type: "PlainText"; text: string } };
    shouldEndSession: boolean;
  };
}

export interface AlexaVerification {
  ok: boolean;
  reason?: string;
}

type CachedChain = {
  chain: X509Certificate[];
  expiresAt: number;
};

const certCache = new Map<string, CachedChain>();
let trustedRoots: X509Certificate[] | null = null;

function getTrustedRoots(): X509Certificate[] {
  if (!trustedRoots) {
    trustedRoots = rootCertificates.map((pem) => new X509Certificate(pem));
  }
  return trustedRoots;
}

function isDeployed(): boolean {
  return process.env.VERCEL === "1" || process.env.NODE_ENV === "production";
}

export function isValidAlexaCertUrl(raw: string | null): boolean {
  if (!raw) return false;

  try {
    const url = new URL(raw);
    return (
      url.protocol === "https:" &&
      url.hostname === "s3.amazonaws.com" &&
      (url.port === "" || url.port === "443") &&
      url.pathname.startsWith("/echo.api/")
    );
  } catch {
    return false;
  }
}

function splitPemChain(pem: string): string[] {
  return (
    pem.match(/-----BEGIN CERTIFICATE-----[\s\S]+?-----END CERTIFICATE-----/g) ?? []
  );
}

function chainIsTrusted(chain: X509Certificate[]): boolean {
  const now = Date.now();

  for (const cert of chain) {
    const validFrom = Date.parse(cert.validFrom);
    const validTo = Date.parse(cert.validTo);

    if (!Number.isFinite(validFrom) || !Number.isFinite(validTo)) return false;
    if (now < validFrom || now > validTo) return false;
  }

  for (let index = 0; index < chain.length - 1; index += 1) {
    try {
      if (!chain[index].verify(chain[index + 1].publicKey)) return false;
    } catch {
      return false;
    }
  }

  const last = chain[chain.length - 1];

  try {
    if (last.verify(last.publicKey)) {
      const fingerprint = last.fingerprint256;
      return getTrustedRoots().some((root) => root.fingerprint256 === fingerprint);
    }

    return getTrustedRoots().some((root) => {
      try {
        return last.verify(root.publicKey);
      } catch {
        return false;
      }
    });
  } catch {
    return false;
  }
}

async function getCertificateChain(
  certUrl: string,
): Promise<{ ok: true; chain: X509Certificate[] } | { ok: false; reason: string }> {
  const cached = certCache.get(certUrl);
  if (cached && cached.expiresAt > Date.now()) {
    return { ok: true, chain: cached.chain };
  }

  try {
    const response = await fetch(certUrl, {
      redirect: "error",
      signal: AbortSignal.timeout(5000),
    });

    if (!response.ok) {
      return { ok: false, reason: `certificado HTTP ${response.status}` };
    }

    const contentLength = Number(response.headers.get("content-length") ?? "0");
    if (contentLength > MAX_CERT_BYTES) {
      return { ok: false, reason: "certificado grande demais" };
    }

    const pem = await response.text();
    if (pem.length > MAX_CERT_BYTES) {
      return { ok: false, reason: "certificado grande demais" };
    }

    const pems = splitPemChain(pem);
    if (pems.length === 0) {
      return { ok: false, reason: "cadeia de certificados vazia" };
    }

    const chain = pems.map((item) => new X509Certificate(item));
    if (!chainIsTrusted(chain)) {
      return { ok: false, reason: "cadeia de certificados não confiável" };
    }

    certCache.set(certUrl, {
      chain,
      expiresAt: Date.now() + CERT_CACHE_TTL_MS,
    });

    return { ok: true, chain };
  } catch (error) {
    return {
      ok: false,
      reason:
        error instanceof Error ? error.message : "falha ao baixar certificado",
    };
  }
}

export async function verifyAlexaSignature(
  request: Request,
  rawBody: string,
): Promise<AlexaVerification> {
  // Apenas para desenvolvimento local. Em produção, o bypass é ignorado.
  if (process.env.ALEXA_SKIP_SIGNATURE === "1" && !isDeployed()) {
    return { ok: true };
  }

  const certUrl = request.headers.get("signaturecertchainurl");
  if (!certUrl || !isValidAlexaCertUrl(certUrl)) {
    return { ok: false, reason: "URL do certificado inválida" };
  }

  const signature256 = request.headers.get("signature-256");
  const signature = request.headers.get("signature");
  const encoded = signature256 ?? signature;

  if (!encoded) {
    return { ok: false, reason: "assinatura ausente" };
  }

  const chainResult = await getCertificateChain(certUrl);
  if (!chainResult.ok) return chainResult;

  try {
    if (chainResult.chain[0].checkHost(CERT_HOST) !== CERT_HOST) {
      return { ok: false, reason: "certificado não cobre echo-api.amazon.com" };
    }
  } catch {
    return { ok: false, reason: "falha ao validar host do certificado" };
  }

  try {
    const verifier = createVerify(signature256 ? "RSA-SHA256" : "RSA-SHA1");
    verifier.update(rawBody, "utf8");
    verifier.end();

    if (
      !verifier.verify(
        chainResult.chain[0].publicKey,
        Buffer.from(encoded, "base64"),
      )
    ) {
      return { ok: false, reason: "assinatura inválida" };
    }
  } catch {
    return { ok: false, reason: "falha ao verificar assinatura" };
  }

  return { ok: true };
}

export function isAlexaApplication(envelope: AlexaEnvelope): boolean {
  const expected = process.env.ALEXA_SKILL_ID?.trim();
  if (!expected) return false;

  return envelope.context?.System?.application?.applicationId === expected;
}

export function isFreshAlexaRequest(envelope: AlexaEnvelope): boolean {
  const timestamp = Date.parse(envelope.request.timestamp);

  return (
    Number.isFinite(timestamp) &&
    Math.abs(Date.now() - timestamp) <= MAX_REQUEST_AGE_MS
  );
}

export function isAllowedAlexaUser(userId: string | undefined): boolean {
  if (!userId) return false;

  const allowed = (process.env.ALEXA_ALLOWED_USER_ID ?? "")
    .split(",")
    .map((id) => id.trim())
    .filter(Boolean);

  return allowed.length > 0 && allowed.includes(userId);
}

export function alexaSpeech(
  text: string,
  shouldEndSession = true,
  reprompt?: string,
): AlexaSpeech {
  const outputSpeech = { type: "PlainText" as const, text };
  const repromptSpeech = reprompt
    ? { outputSpeech: { type: "PlainText" as const, text: reprompt } }
    : undefined;

  return {
    version: "1.0",
    response: {
      outputSpeech,
      ...(repromptSpeech ? { reprompt: repromptSpeech } : {}),
      shouldEndSession,
    },
  };
}

export function toVoiceText(input: string, maxLength = 600): string {
  let text = input
    .replace(/```[\s\S]*?```/g, " ")
    .replace(/`([^`]+)`/g, "$1")
    .replace(/!\[([^\]]*)\]\([^)]*\)/g, "$1")
    .replace(/\[([^\]]+)\]\([^)]*\)/g, "$1")
    .replace(/^#{1,6}\s+/gm, "")
    .replace(/[*_~]/g, "")
    .replace(/^\s*[-*•]\s+/gm, "")
    .replace(/[\u{1F000}-\u{1FAFF}\u{2600}-\u{27BF}\u{FE0F}]/gu, "")
    .replace(
      /\b[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}\b/gi,
      "",
    )
    .replace(/\s+/g, " ")
    .trim();

  if (text.length <= maxLength) return text;

  const cut = text.slice(0, maxLength);
  const stop = Math.max(
    cut.lastIndexOf(". "),
    cut.lastIndexOf("! "),
    cut.lastIndexOf("? "),
  );

  text = stop > maxLength * 0.5 ? cut.slice(0, stop + 1) : cut;

  return text.trim();
}
