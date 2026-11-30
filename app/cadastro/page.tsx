"use client";

import { useRef, useState } from "react";
import { useRouter } from "next/navigation";
import Link from "next/link";
import { BadgeCheck, BriefcaseMedical, IdCard, ClipboardList, Eye, EyeOff, LockKeyhole, Mail, MapPin, PawPrint, Phone, ShieldCheck, Stethoscope, User } from "lucide-react";
import { errorMessage, prestadorTypeLabels } from "@/lib/format";
import type { TipoPrestador } from "@/lib/types";

import { ZoopLogo } from "@/components/zoop/brand";
import { BotaoGoogle } from "@/components/zoop/google-login";
import { authService } from "@/lib/services";
import { dashboardPathFor, useAuth } from "@/lib/auth";

const UFS = ["AC", "AL", "AP", "AM", "BA", "CE", "DF", "ES", "GO", "MA", "MT", "MS", "MG", "PA", "PB", "PR", "PE", "PI", "RJ", "RN", "RS", "RO", "RR", "SC", "SP", "SE", "TO"];

export default function CadastroPage() {
  const router = useRouter();
  const { signIn, setTutorId, setNome, setFotoUrl } = useAuth();
  const [role, setRole] = useState<"tutor" | "professional">("tutor");
  const [tipo, setTipo] = useState<TipoPrestador>("VETERINARIO");
  const pedeCrmv = tipo === "VETERINARIO" || tipo === "CLINICA_VETERINARIA";
  const [showPassword, setShowPassword] = useState(false);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState("");

  // Usado pelo botão do Google, que não passa pela validação (required) do formulário.
  const termosGoogle = useRef<HTMLInputElement>(null);

  // O navegador só envia o formulário com a caixa marcada (required); o backend confere de novo.
  const aceiteDosTermos = (
    <label className="zoop-auth-termos">
      <input ref={termosGoogle} name="aceitouTermos" type="checkbox" required />
      <span>Li e aceito os <Link href="/termos" target="_blank">termos de uso</Link> e a <Link href="/privacidade" target="_blank">política de privacidade</Link>.</span>
    </label>
  );

  async function submit(event: React.FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setError("");
    setLoading(true);
    const form = new FormData(event.currentTarget);
    const nome = String(form.get("nome") ?? "");
    const email = String(form.get("email") ?? "");
    const senha = String(form.get("senha") ?? "");
    const confirmar = String(form.get("confirmar") ?? "");

    if (senha !== confirmar) {
      setError("As senhas não coincidem.");
      setLoading(false);
      return;
    }

    try {
      if (role === "professional") {
        await authService.registerProfissional({
          type: String(form.get("type")) as TipoPrestador,
          nomePrestador: nome.trim(),
          email: email.trim(),
          senha,
          telefone: String(form.get("telefone") ?? "").trim(),
          cidade: String(form.get("cidade") ?? "").trim(),
          bairro: String(form.get("bairro") ?? "").trim(),
          servicos: String(form.get("servicos") ?? "").trim(),
          documento: String(form.get("documento") ?? "").trim(),
          ...(pedeCrmv ? { crmv: String(form.get("crmv") ?? "").trim(), crmvUf: String(form.get("crmvUf") ?? "") } : {}),
          aceitouTermos: true,
        });
        const { token } = await authService.login({ email, senha });
        signIn(token);
        const me = await authService.me();
        setNome(me.nome);
        setFotoUrl(me.fotoUrl ?? null);
        // Com a mensalidade pendente, o painel leva direto para a tela de assinatura.
        router.push("/profissional");
        return;
      }
      await authService.register({ nome, email, senha, aceitouTermos: true });
      await entrarComoTutor(await authService.login({ email, senha }));
    } catch (err: unknown) {
      setError(errorMessage(err, "Não foi possível criar sua conta. Verifique os dados e tente novamente."));
      setLoading(false);
    }
  }

  async function entrarComoTutor({ token }: { token: string }) {
    signIn(token);
    const me = await authService.me();
    if (me.role === "ROLE_TUTOR") setTutorId(me.id);
    setNome(me.nome);
    setFotoUrl(me.fotoUrl ?? null);
    // Quem já tinha conta com o mesmo Gmail (inclusive profissional) entra nela.
    router.push(dashboardPathFor(me.role));
  }

  async function cadastrarComGoogle(credencial: string) {
    setError("");
    if (!termosGoogle.current?.checked) {
      setError("Marque o aceite dos termos de uso e da política de privacidade para continuar com o Google.");
      return;
    }
    setLoading(true);
    try {
      await entrarComoTutor(await authService.loginGoogle(credencial, true));
    } catch (err: unknown) {
      setError(errorMessage(err, "Não foi possível criar sua conta com o Google."));
      setLoading(false);
    }
  }

  return (
    <main className="zoop-login-page">
      <header className="zoop-login-header"><ZoopLogo compact /><Link href="/">Voltar ao site</Link></header>
      <section className="zoop-login-visual">
        <div className="zoop-login-visual__orb" aria-hidden="true" />
        <div className="zoop-login-brand-copy">
          <span className="zoop-eyebrow">Bem-vindo à Zoop</span>
          <h1>Conectando quem <strong>ama</strong>,<br />com quem <strong>cuida.</strong></h1>
          <p>Crie sua conta gratuita e comece a cuidar do seu pet com quem entende.</p>
          <div><span><ShieldCheck /> Profissionais verificados</span><span><PawPrint /> Tudo sobre seu pet em um só lugar</span></div>
        </div>
        <div className="zoop-login-pets" role="img" aria-label="Golden Retriever e gato da Zoop" />
      </section>

      <section className="zoop-login-form-wrap">
        <form className="zoop-login-card" onSubmit={submit}>
          <span className="zoop-eyebrow">Comece agora</span>
          <h2>Criar conta na Zoop</h2>
          <p>Escolha o tipo de conta pra continuar.</p>
          <div className="zoop-role-selector" role="tablist" aria-label="Tipo de conta">
            <button className={role === "tutor" ? "is-active" : ""} type="button" role="tab" aria-selected={role === "tutor"} onClick={() => { setRole("tutor"); setError(""); }}><PawPrint /> Sou tutor</button>
            <button className={role === "professional" ? "is-active" : ""} type="button" role="tab" aria-selected={role === "professional"} onClick={() => { setRole("professional"); setError(""); }}><BriefcaseMedical /> Sou profissional</button>
          </div>

          {role === "tutor" ? (
            <>
              <label className="zoop-auth-field"><span>Nome</span><div><User /><input name="nome" type="text" placeholder="Seu nome completo" autoComplete="name" required /></div></label>
              <label className="zoop-auth-field"><span>E-mail</span><div><Mail /><input name="email" type="email" placeholder="seuemail@exemplo.com" autoComplete="email" required /></div></label>
              <label className="zoop-auth-field"><span>Senha</span><div><LockKeyhole /><input name="senha" type={showPassword ? "text" : "password"} autoComplete="new-password" minLength={6} required /><button type="button" onClick={() => setShowPassword((value) => !value)} aria-label={showPassword ? "Ocultar senha" : "Mostrar senha"}>{showPassword ? <EyeOff /> : <Eye />}</button></div></label>
              <label className="zoop-auth-field"><span>Confirmar senha</span><div><LockKeyhole /><input name="confirmar" type={showPassword ? "text" : "password"} autoComplete="new-password" minLength={6} required /></div></label>
              {aceiteDosTermos}
              {error && <p className="zoop-auth-error" role="alert">{error}</p>}
              <button className={`zoop-primary-button zoop-login-submit ${loading ? "is-loading" : ""}`} type="submit" disabled={loading}><span>{loading ? "Criando conta..." : "Criar conta"}</span><i /></button>
              <BotaoGoogle texto="signup_with" divisor="antes" onCredencial={cadastrarComGoogle} />
            </>
          ) : (
            <>
              <label className="zoop-auth-field"><span>Nome do profissional ou do estabelecimento</span><div><User /><input name="nome" type="text" maxLength={120} autoComplete="organization" required /></div></label>
              <label className="zoop-auth-field"><span>Tipo de serviço</span><div><Stethoscope /><select name="type" value={tipo} onChange={(event) => setTipo(event.target.value as TipoPrestador)} required>{(Object.keys(prestadorTypeLabels) as TipoPrestador[]).map((tipo) => <option key={tipo} value={tipo}>{prestadorTypeLabels[tipo]}</option>)}</select></div></label>
              <label className="zoop-auth-field"><span>CPF ou CNPJ</span><div><IdCard /><input name="documento" type="text" inputMode="numeric" placeholder="Só números" pattern="[0-9.\-\/ ]{11,18}" title="CPF com 11 dígitos ou CNPJ com 14" required /></div></label>
              {pedeCrmv && (
                <div className="zoop-auth-row">
                  <label className="zoop-auth-field"><span>CRMV</span><div><BadgeCheck /><input name="crmv" type="text" inputMode="numeric" maxLength={10} required /></div></label>
                  <label className="zoop-auth-field"><span>Estado</span><div><MapPin /><select name="crmvUf" defaultValue="" required><option value="" disabled>UF</option>{UFS.map((uf) => <option key={uf}>{uf}</option>)}</select></div></label>
                </div>
              )}
              <label className="zoop-auth-field"><span>Telefone</span><div><Phone /><input name="telefone" type="tel" placeholder="(71) 99999-0000" autoComplete="tel" required /></div></label>
              <label className="zoop-auth-field"><span>Cidade</span><div><MapPin /><input name="cidade" type="text" autoComplete="address-level2" required /></div></label>
              <label className="zoop-auth-field"><span>Bairro</span><div><MapPin /><input name="bairro" type="text" required /></div></label>
              <label className="zoop-auth-field"><span>Serviços, separados por vírgula</span><div><ClipboardList /><input name="servicos" type="text" placeholder="Consulta, Vacinação, Banho" required /></div></label>
              <label className="zoop-auth-field"><span>E-mail</span><div><Mail /><input name="email" type="email" placeholder="seuemail@exemplo.com" autoComplete="email" required /></div></label>
              <label className="zoop-auth-field"><span>Senha (6 a 72 caracteres)</span><div><LockKeyhole /><input name="senha" type={showPassword ? "text" : "password"} autoComplete="new-password" minLength={6} maxLength={72} required /><button type="button" onClick={() => setShowPassword((value) => !value)} aria-label={showPassword ? "Ocultar senha" : "Mostrar senha"}>{showPassword ? <EyeOff /> : <Eye />}</button></div></label>
              <label className="zoop-auth-field"><span>Confirmar senha</span><div><LockKeyhole /><input name="confirmar" type={showPassword ? "text" : "password"} autoComplete="new-password" minLength={6} maxLength={72} required /></div></label>
              <p className="zoop-auth-nota">Profissionais pagam uma mensalidade para aparecer na busca e receber agendamentos. Depois do cadastro você vê as condições e faz a assinatura em uma página segura do Stripe. O selo de profissional verificado é concedido pela equipe Zoop depois de conferir o CPF ou CNPJ e, para veterinários e clínicas, o CRMV.</p>
              {aceiteDosTermos}
              {error && <p className="zoop-auth-error" role="alert">{error}</p>}
              <button className={`zoop-primary-button zoop-login-submit ${loading ? "is-loading" : ""}`} type="submit" disabled={loading}><span>{loading ? "Criando conta..." : "Criar conta profissional"}</span><i /></button>
            </>
          )}

          <div className="zoop-login-divider"><span>ou</span></div>
          <p className="zoop-create-account">Já tenho conta <Link href="/entrar">Entrar</Link></p>
          <small><ShieldCheck /> Seus dados são protegidos por criptografia.</small>
        </form>
      </section>
    </main>
  );
}
