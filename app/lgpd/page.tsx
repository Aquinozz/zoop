import Link from "next/link";

import { DocumentoLegal, EmailDeContato } from "@/components/zoop/documento-legal";

export default function LgpdPage() {
  return (
    <DocumentoLegal titulo="LGPD: seus direitos na Zoop" atualizadoEm="30 de novembro de 2026">
      <p>
        A Lei Geral de Proteção de Dados (Lei 13.709/2018) garante que você saiba o que é feito com os seus dados pessoais
        e decida sobre eles. Esta página reúne, num lugar só, como cada direito funciona na Zoop. Os detalhes sobre quais dados
        guardamos e com quem compartilhamos estão na <Link href="/privacidade">política de privacidade</Link>.
      </p>

      <h2>1. Quem cuida dos seus dados</h2>
      <p>
        A Zoop é a controladora dos dados tratados na plataforma: decide como eles são usados e responde por isso. Pedidos
        sobre dados pessoais, inclusive para o encarregado (a pessoa responsável pela comunicação com os titulares e com a
        ANPD), são atendidos pelo e-mail <EmailDeContato />.
      </p>

      <h2>2. Seus direitos e como exercer cada um</h2>
      <ul>
        <li>
          <strong>Confirmação e acesso:</strong> veja o que está guardado direto no site (perfil, pets, agendamentos, mensagens
          e avaliações) ou peça por e-mail uma cópia completa.
        </li>
        <li>
          <strong>Correção:</strong> edite a qualquer momento o <Link href="/comunidade/perfil/me">seu perfil</Link>, os{" "}
          <Link href="/tutor/pets">seus pets</Link> ou, se você é profissional, o{" "}
          <Link href="/profissional/servicos">perfil profissional</Link>.
        </li>
        <li>
          <strong>Eliminação:</strong> exclua a conta em <Link href="/conta">Privacidade e conta</Link>. Os dados pessoais
          são apagados ou anonimizados na hora, como descrito na política de privacidade.
        </li>
        <li>
          <strong>Anonimização, bloqueio ou eliminação de dados desnecessários:</strong> se achar que guardamos algo além do
          necessário ou em desacordo com a lei, peça por e-mail.
        </li>
        <li>
          <strong>Acesso e portabilidade:</strong> em{" "}
          <Link href="/conta">Privacidade e conta</Link>, &quot;Baixar meus dados&quot; gera na hora uma cópia em formato
          estruturado (JSON), para você conferir ou levar a outro serviço.
        </li>
        <li>
          <strong>Informação sobre compartilhamento:</strong> a lista de fornecedores que recebem dados está na{" "}
          <Link href="/privacidade">política de privacidade</Link> (seção 4).
        </li>
        <li>
          <strong>Consentimento:</strong> o único dado que depende da sua permissão é a localização do navegador, usada para
          mostrar profissionais por perto. Você pode negar ou revogar a permissão nas configurações do navegador, e a busca
          continua funcionando pelo bairro.
        </li>
        <li>
          <strong>Oposição:</strong> você pode se opor a um tratamento feito por legítimo interesse (como moderação e
          prevenção de fraude) escrevendo para o e-mail acima; avaliamos cada pedido.
        </li>
        <li>
          <strong>Revisão de decisões automatizadas:</strong> a Zoop não toma decisões automatizadas que afetem os seus
          interesses. A ordem dos resultados da busca segue critérios que você escolhe: avaliação, preço ou nome.
        </li>
      </ul>

      <h2>3. Como fazer um pedido</h2>
      <p>
        Escreva para <EmailDeContato /> a partir do e-mail da sua conta, dizendo qual direito quer exercer. Se o pedido vier de
        outro endereço, podemos pedir uma confirmação de que a conta é sua, para não entregar dados a outra pessoa. A
        confirmação de que tratamos seus dados é respondida na hora, e os demais pedidos em até 15 dias. O atendimento é
        gratuito.
      </p>

      <h2>4. Bases legais</h2>
      <p>
        Tratamos dados para cumprir o contrato com você (conta, agendamentos, chat e avaliações), para cumprir obrigações
        legais (registros de cobrança) e por legítimo interesse (segurança, moderação e a conferência do CPF/CNPJ e do CRMV dos
        profissionais para o selo de verificado). Não vendemos dados nem fazemos perfis
        para publicidade.
      </p>

      <h2>5. Incidentes de segurança</h2>
      <p>
        Se acontecer um incidente com os seus dados que possa causar risco ou dano relevante, comunicamos você e a ANPD,
        dizendo o que aconteceu, quais dados foram afetados e o que foi feito.
      </p>

      <h2>6. Se não ficar satisfeito</h2>
      <p>
        Você pode reclamar à Autoridade Nacional de Proteção de Dados (ANPD) em{" "}
        <a href="https://www.gov.br/anpd" target="_blank" rel="noreferrer">gov.br/anpd</a>, de preferência depois de falar com a
        gente, para tentarmos resolver primeiro.
      </p>
    </DocumentoLegal>
  );
}
