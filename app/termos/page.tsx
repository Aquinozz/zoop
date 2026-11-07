import Link from "next/link";

import { DocumentoLegal, EmailDeContato } from "@/components/zoop/documento-legal";

export default function TermosPage() {
  return (
    <DocumentoLegal titulo="Termos de uso" atualizadoEm="6 de novembro de 2026">
      <p>
        Estes termos valem para quem usa a Zoop, plataforma que aproxima tutores de pets e profissionais de serviços para
        pets (veterinários, banho e tosa, pet shops, passeadores, cuidadores e hospedagens). Ao criar uma conta, você
        concorda com eles e com a <Link href="/privacidade">política de privacidade</Link>.
      </p>

      <h2>1. O que a Zoop faz</h2>
      <p>
        A Zoop oferece a busca de profissionais, a agenda de atendimentos, o chat, as avaliações e a comunidade. Os serviços
        para os pets são prestados pelos próprios profissionais, que respondem pelo atendimento, pelos preços que informam e
        pelo cumprimento das normas da profissão. A Zoop não é parte do atendimento nem recebe o pagamento por ele.
      </p>

      <h2>2. Sua conta</h2>
      <ul>
        <li>Você precisa ter 18 anos ou mais e informar dados verdadeiros.</li>
        <li>A senha é pessoal. Avise a equipe se suspeitar que alguém entrou na sua conta.</li>
        <li>Você pode excluir a conta quando quiser, no menu da conta, em &quot;Privacidade e conta&quot;.</li>
      </ul>

      <h2>3. Profissionais</h2>
      <ul>
        <li>
          Para aparecer na busca e receber agendamentos, o profissional paga uma mensalidade, cobrada pelo Stripe. O valor e
          as condições aparecem antes da assinatura, que pode ser cancelada a qualquer momento pelo portal do Stripe.
        </li>
        <li>O selo de verificado é concedido pela equipe Zoop depois de conferir o cadastro e pode ser retirado.</li>
        <li>O profissional se compromete a manter horários, serviços e preços atualizados e a honrar os agendamentos que confirmar.</li>
      </ul>

      <h2>4. Agendamentos, chat e avaliações</h2>
      <ul>
        <li>Cancele o quanto antes o agendamento a que não puder comparecer; a outra parte é avisada.</li>
        <li>Só quem foi atendido avalia, uma vez por atendimento. A avaliação deve relatar a experiência real.</li>
      </ul>

      <h2>5. Comunidade e conteúdo</h2>
      <p>
        Você é responsável pelo que publica. Não é permitido publicar conteúdo ilegal, ofensivo, discriminatório, enganoso,
        com dados de outras pessoas sem autorização ou que exponha animais a maus-tratos. Qualquer pessoa pode denunciar uma
        publicação ou mensagem, e a moderação pode ocultá-la. Ao publicar, você autoriza a Zoop a exibir o conteúdo na
        plataforma enquanto ele estiver publicado.
      </p>

      <h2>6. Suspensão</h2>
      <p>
        A Zoop pode desativar contas que descumpram estes termos, que ofereçam risco a outras pessoas ou aos animais, ou
        por ordem de autoridade competente.
      </p>

      <h2>7. Responsabilidade</h2>
      <p>
        A Zoop se esforça para manter a plataforma disponível e segura, mas ela pode passar por interrupções e manutenções.
        A Zoop não responde por atos dos profissionais ou dos tutores, nem por danos decorrentes do atendimento, ressalvados
        os direitos garantidos pelo Código de Defesa do Consumidor.
      </p>

      <h2>8. Mudanças e contato</h2>
      <p>
        Quando estes termos mudarem, a data acima será atualizada e as mudanças relevantes serão avisadas no site. Dúvidas:{" "}
        <EmailDeContato />. Vale a legislação brasileira.
      </p>
    </DocumentoLegal>
  );
}
