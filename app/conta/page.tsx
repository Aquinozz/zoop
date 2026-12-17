"use client";

import { FormEvent, useEffect, useState } from "react";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { Download, KeyRound, Trash2 } from "lucide-react";

import { BotaoGoogle } from "@/components/zoop/google-login";
import { PageIntro } from "@/components/zoop/ui";
import { useAuth } from "@/lib/auth";
import { errorMessage } from "@/lib/format";
import { authService, usuarioService } from "@/lib/services";

export default function ContaPage() {
  const router = useRouter();
  const { user, signOut } = useAuth();
  const [senha, setSenha] = useState("");
  const [excluindo, setExcluindo] = useState(false);
  const [erro, setErro] = useState("");
  const [comGoogle, setComGoogle] = useState(false);
  const [ciente, setCiente] = useState(false);
  const [baixando, setBaixando] = useState(false);
  const [erroDados, setErroDados] = useState("");
  const profissional = user?.role === "ROLE_PROFISSIONAL";

  // Contas criadas pelo Google não têm senha conhecida: a exclusão é confirmada entrando de novo com o Google.
  useEffect(() => {
    authService.me().then((me) => setComGoogle(me.senhaDefinida === false)).catch(() => undefined);
  }, []);

  function excluirComSenha(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    excluir({ senha });
  }

  async function baixarDados() {
    setErroDados("");
    setBaixando(true);
    try {
      const dados = await usuarioService.meusDados();
      const url = URL.createObjectURL(new Blob([JSON.stringify(dados, null, 2)], { type: "application/json" }));
      const link = document.createElement("a");
      link.href = url;
      link.download = "zoop-meus-dados.json";
      link.click();
      URL.revokeObjectURL(url);
    } catch (err) {
      setErroDados(errorMessage(err, "Não foi possível gerar a cópia. Tente novamente."));
    } finally {
      setBaixando(false);
    }
  }

  async function excluir(confirmacao: { senha?: string; credencialGoogle?: string }) {
    setErro("");
    setExcluindo(true);
    try {
      await usuarioService.excluirConta(confirmacao);
      signOut();
      router.replace("/");
    } catch (err) {
      setErro(errorMessage(err, "Não foi possível excluir a conta. Tente novamente."));
      setExcluindo(false);
    }
  }

  return (
    <div className="zoop-page zoop-stagger">
      <PageIntro title="Privacidade e conta" description="Seus dados na Zoop, a senha e a exclusão da conta." />

      <section className="zoop-panel zoop-reveal zoop-conta">
        <h2>Seus dados</h2>
        <p>
          Saiba quais dados guardamos e por quê na <Link href="/privacidade">política de privacidade</Link>. As regras de uso
          estão nos <Link href="/termos">termos de uso</Link>. Para corrigir nome, foto ou apresentação, edite o{" "}
          <Link href={profissional ? "/profissional/servicos" : "/comunidade/perfil/me"}>seu perfil</Link>.
        </p>
        <p>Baixe uma cópia de tudo o que guardamos sobre você (conta, pets, agendamentos, mensagens e publicações) em JSON.</p>
        {erroDados && <p className="zoop-auth-error" role="alert">{erroDados}</p>}
        <button type="button" className="zoop-secondary-button" onClick={baixarDados} disabled={baixando}>
          <Download /> {baixando ? "Gerando..." : "Baixar meus dados"}
        </button>
      </section>

      <SenhaDaConta comGoogle={comGoogle} onSenhaCriada={() => setComGoogle(false)} />

      {user?.role !== "ROLE_ADMIN" && (
        <section className="zoop-panel zoop-reveal zoop-conta zoop-conta--excluir">
          <h2>Excluir conta</h2>
          <p>A exclusão é imediata e não pode ser desfeita. Ao excluir:</p>
          <ul>
            <li>nome, e-mail, fotos, apresentação{profissional ? ", telefone, endereço" : ""}, publicações, comentários e notificações são apagados;</li>
            <li>os agendamentos futuros são cancelados, e a outra parte é avisada;</li>
            {profissional && <li>a mensalidade é cancelada no Stripe na hora, sem novas cobranças;</li>}
            <li>atendimentos passados, avaliações e conversas ficam no histórico da outra pessoa como &quot;Conta excluída&quot;.</li>
          </ul>
          {comGoogle ? (
            <div className="zoop-form-grid">
              <label className="zoop-auth-termos">
                <input type="checkbox" checked={ciente} onChange={(event) => setCiente(event.target.checked)} />
                <span>Entendo que a exclusão é imediata e não pode ser desfeita.</span>
              </label>
              {ciente && (
                <>
                  <p className="zoop-booking-hint">Sua conta foi criada com o Google. Para confirmar, entre com o mesmo Google; a conta é excluída em seguida.</p>
                  {excluindo ? <p>Excluindo...</p> : <BotaoGoogle texto="signin_with" onCredencial={(credencialGoogle) => excluir({ credencialGoogle })} />}
                </>
              )}
              {erro && <p className="zoop-auth-error" role="alert">{erro}</p>}
            </div>
          ) : (
            <form className="zoop-form-grid" onSubmit={excluirComSenha}>
              <label>
                <span>Digite sua senha para confirmar</span>
                <input type="password" autoComplete="current-password" value={senha} onChange={(event) => setSenha(event.target.value)} required />
              </label>
              {erro && <p className="zoop-auth-error" role="alert">{erro}</p>}
              <button className="zoop-danger-button" type="submit" disabled={excluindo || !senha}>
                <Trash2 /> {excluindo ? "Excluindo..." : "Excluir minha conta"}
              </button>
            </form>
          )}
        </section>
      )}
    </div>
  );
}

/** Trocar a senha; nas contas criadas pelo Google, criar uma (confirmando com o Google) para entrar também por e-mail. */
function SenhaDaConta({ comGoogle, onSenhaCriada }: { comGoogle: boolean; onSenhaCriada: () => void }) {
  const [atual, setAtual] = useState("");
  const [nova, setNova] = useState("");
  const [repetida, setRepetida] = useState("");
  const [salvando, setSalvando] = useState(false);
  const [erro, setErro] = useState("");
  const [ok, setOk] = useState("");
  const conferida = nova.length >= 6 && nova === repetida;

  async function salvar(confirmacao: { senhaAtual?: string; credencialGoogle?: string }) {
    setErro("");
    setOk("");
    if (nova.length < 6) return setErro("A nova senha precisa ter pelo menos 6 caracteres.");
    if (nova !== repetida) return setErro("As duas senhas novas não são iguais.");
    setSalvando(true);
    try {
      await usuarioService.trocarSenha({ ...confirmacao, novaSenha: nova });
      setAtual("");
      setNova("");
      setRepetida("");
      setOk(comGoogle ? "Senha criada. Agora você também entra com e-mail e senha." : "Senha alterada.");
      if (comGoogle) onSenhaCriada();
    } catch (err) {
      setErro(errorMessage(err, "Não foi possível salvar a senha. Tente novamente."));
    } finally {
      setSalvando(false);
    }
  }

  return (
    <section className="zoop-panel zoop-reveal zoop-conta zoop-conta--senha">
      <h2>{comGoogle ? "Criar senha" : "Alterar senha"}</h2>
      {comGoogle && <p>Sua conta foi criada com o Google. Crie uma senha para entrar também com e-mail e senha.</p>}
      <form className="zoop-form-grid" onSubmit={(event: FormEvent<HTMLFormElement>) => { event.preventDefault(); if (!comGoogle) salvar({ senhaAtual: atual }); }}>
        {!comGoogle && (
          <label>
            <span>Senha atual</span>
            <input type="password" autoComplete="current-password" value={atual} onChange={(event) => setAtual(event.target.value)} required />
          </label>
        )}
        <label>
          <span>Nova senha</span>
          <input type="password" autoComplete="new-password" minLength={6} maxLength={72} value={nova} onChange={(event) => setNova(event.target.value)} required />
        </label>
        <label>
          <span>Repita a nova senha</span>
          <input type="password" autoComplete="new-password" minLength={6} maxLength={72} value={repetida} onChange={(event) => setRepetida(event.target.value)} required />
        </label>
        {erro && <p className="zoop-auth-error" role="alert">{erro}</p>}
        {ok && <p className="zoop-booking-hint" role="status">{ok}</p>}
        {comGoogle ? (
          conferida
            ? (salvando ? <p>Salvando...</p> : <BotaoGoogle texto="continue_with" onCredencial={(credencialGoogle) => salvar({ credencialGoogle })} />)
            : <p className="zoop-booking-hint">Preencha a senha duas vezes; depois confirme entrando com o Google.</p>
        ) : (
          <button className="zoop-secondary-button" type="submit" disabled={salvando || !atual || !nova || !repetida}>
            <KeyRound /> {salvando ? "Salvando..." : "Salvar nova senha"}
          </button>
        )}
      </form>
    </section>
  );
}
