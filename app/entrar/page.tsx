"use client";

import { useEffect, useState } from "react";
import { useRouter } from "next/navigation";
import Link from "next/link";
import { Eye, EyeOff, LockKeyhole, Mail, PawPrint, ShieldCheck } from "lucide-react";

import { ZoopLogo } from "@/components/zoop/brand";
import { BotaoGoogle } from "@/components/zoop/google-login";
import { authService } from "@/lib/services";
import { dashboardPathFor, useAuth } from "@/lib/auth";
import { errorMessage } from "@/lib/format";

const TEST_ACCOUNTS = [
  { label: "Tutor", email: "bianca@email.com" },
  { label: "Profissional", email: "clinica@petfeliz.com" },
];
const TEST_PASSWORD = "123456";

export default function LoginPage() {
  const router = useRouter();
  const { signIn, setTutorId, setPrestadorId, setNome, setFotoUrl } = useAuth();
  const [email, setEmail] = useState("");
  const [senha, setSenha] = useState("");
  const [showPassword, setShowPassword] = useState(false);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState("");
  const [contato, setContato] = useState("");

  useEffect(() => {
    authService.contato().then(setContato).catch(() => undefined);
  }, []);

  async function entrar(obterToken: () => Promise<{ token: string }>, erroPadrao: string) {
    setError("");
    setLoading(true);
    try {
      const { token } = await obterToken();
      signIn(token);
      const me = await authService.me();
      setNome(me.nome);
      setFotoUrl(me.fotoUrl ?? null);
      if (me.role === "ROLE_TUTOR") setTutorId(me.id);
      if (me.prestadorModelId) setPrestadorId(me.prestadorModelId);
      router.push(dashboardPathFor(me.role));
    } catch (err: unknown) {
      setError(errorMessage(err, erroPadrao));
      setLoading(false);
    }
  }

  function submit(event: React.FormEvent<HTMLFormElement>) {
    event.preventDefault();
    entrar(() => authService.login({ email: email.trim(), senha }), "Não foi possível entrar. Verifique seu e-mail e senha.");
  }

  return (
    <main className="zoop-login-page">
      <header className="zoop-login-header"><ZoopLogo compact /><Link href="/">Voltar ao site</Link></header>
      <section className="zoop-login-visual">
        <div className="zoop-login-visual__orb" aria-hidden="true" />
        <div className="zoop-login-brand-copy">
          <span className="zoop-eyebrow">Bem-vindo à Zoop</span>
          <h1>Conectando quem <strong>ama</strong>,<br />com quem <strong>cuida.</strong></h1>
          <p>Uma experiência simples e segura para tutores e profissionais.</p>
          <div><span><ShieldCheck /> Profissionais verificados</span><span><PawPrint /> Tudo sobre seu pet em um só lugar</span></div>
        </div>
        <div className="zoop-login-pets" role="img" aria-label="Golden Retriever e gato da Zoop" />
      </section>

      <section className="zoop-login-form-wrap">
        <form className="zoop-login-card" onSubmit={submit}>
          <span className="zoop-eyebrow">Acesso seguro</span>
          <h2>Entrar na Zoop</h2>
          <p>Acesse sua conta para cuidar de quem você ama.</p>
          <BotaoGoogle texto="signin_with" divisor="depois" onCredencial={(credencial) => entrar(() => authService.loginGoogle(credencial), "Não foi possível entrar com o Google.")} />
          <label className="zoop-auth-field"><span>E-mail</span><div><Mail /><input name="email" type="email" placeholder="seuemail@exemplo.com" value={email} onChange={(event) => setEmail(event.target.value)} autoComplete="email" required /></div></label>
          <label className="zoop-auth-field"><span>Senha</span><div><LockKeyhole /><input name="senha" type={showPassword ? "text" : "password"} value={senha} onChange={(event) => setSenha(event.target.value)} autoComplete="current-password" required /><button type="button" onClick={() => setShowPassword((value) => !value)} aria-label={showPassword ? "Ocultar senha" : "Mostrar senha"}>{showPassword ? <EyeOff /> : <Eye />}</button></div></label>
          {error && <p className="zoop-auth-error" role="alert">{error}</p>}
          <button className={`zoop-primary-button zoop-login-submit ${loading ? "is-loading" : ""}`} type="submit" disabled={loading}><span>{loading ? "Entrando..." : "Entrar"}</span><i /></button>
          <p className="zoop-auth-nota">Esqueceu a senha? Fale com a equipe Zoop{contato && <> pelo e-mail <a href={`mailto:${contato}?subject=${encodeURIComponent("Esqueci minha senha")}`}>{contato}</a></>} para receber uma nova.</p>
          <div className="zoop-login-divider"><span>ou</span></div>
          <p className="zoop-create-account">Ainda não tenho conta <Link href="/cadastro">Criar conta</Link></p>
          <div className="zoop-test-accounts">
            <p>Contas de demonstração <small>(senha {TEST_PASSWORD})</small></p>
            <div>
              {TEST_ACCOUNTS.map((account) => (
                <button type="button" key={account.email} onClick={() => { setEmail(account.email); setSenha(TEST_PASSWORD); setError(""); }}>
                  <strong>{account.label}</strong><span>{account.email}</span>
                </button>
              ))}
            </div>
          </div>
          <small><ShieldCheck /> Seus dados são protegidos por criptografia.</small>
        </form>
      </section>
    </main>
  );
}
