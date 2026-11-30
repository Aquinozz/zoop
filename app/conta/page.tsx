"use client";

import { FormEvent, useEffect, useState } from "react";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { Trash2 } from "lucide-react";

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
  const profissional = user?.role === "ROLE_PROFISSIONAL";

  // Contas criadas pelo Google não têm senha conhecida: a exclusão é confirmada entrando de novo com o Google.
  useEffect(() => {
    authService.me().then((me) => setComGoogle(me.senhaDefinida === false)).catch(() => undefined);
  }, []);

  function excluirComSenha(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    excluir({ senha });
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
      <PageIntro title="Privacidade e conta" description="Seus dados na Zoop e a exclusão da conta." />

      <section className="zoop-panel zoop-reveal zoop-conta">
        <h2>Seus dados</h2>
        <p>
          Saiba quais dados guardamos e por quê na <Link href="/privacidade">política de privacidade</Link>. As regras de uso
          estão nos <Link href="/termos">termos de uso</Link>. Para corrigir nome, foto ou apresentação, edite o{" "}
          <Link href={profissional ? "/profissional/servicos" : "/comunidade/perfil/me"}>seu perfil</Link>.
        </p>
      </section>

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
