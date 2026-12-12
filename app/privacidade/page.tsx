import { DocumentoLegal, EmailDeContato } from "@/components/zoop/documento-legal";

export default function PrivacidadePage() {
  return (
    <DocumentoLegal titulo="Política de privacidade" atualizadoEm="30 de novembro de 2026">
      <p>
        Esta política explica quais dados pessoais a Zoop trata, para quê e como você exerce os seus direitos, conforme a
        Lei Geral de Proteção de Dados (Lei 13.709/2018).
      </p>

      <h2>1. Dados que tratamos</h2>
      <ul>
        <li>
          <strong>Conta:</strong> nome, e-mail e senha (guardada só como resumo criptográfico, nunca em texto). Se você entra
          com o Google, recebemos dele só o nome e o e-mail verificado; a Zoop não tem acesso à sua senha nem ao seu Gmail.
        </li>
        <li><strong>Perfil:</strong> foto, apresentação e cidade, se você preencher.</li>
        <li>
          <strong>Pets:</strong> nome, espécie, raça, idade, fotos e, se você preencher, a ficha (peso, alergias,
          medicação, vacinas e cuidados no atendimento).
        </li>
        <li>
          <strong>Profissionais:</strong> nome do profissional ou do estabelecimento, telefone, cidade, bairro, localização
          aproximada no mapa, serviços, horários e preços. No cadastro, também o CPF ou CNPJ e, de veterinários e clínicas, o
          número do CRMV, usados só para conceder o selo de profissional verificado.
        </li>
        <li>
          <strong>Uso da plataforma:</strong> agendamentos (incluindo o endereço, no atendimento a domicílio), mensagens do
          chat (conversas diretas e grupos), avaliações e respostas a elas, profissionais favoritos, publicações, comentários e notificações.
        </li>
        <li>
          <strong>Localização:</strong> só quando você permite no navegador, para mostrar profissionais por perto. Ela não
          fica guardada na sua conta.
        </li>
        <li>
          <strong>Pagamento:</strong> os dados do cartão são digitados direto no Stripe e não passam pela Zoop. Guardamos só
          o identificador da assinatura e a situação dela.
        </li>
      </ul>

      <h2>2. Para que usamos e com que base legal</h2>
      <ul>
        <li>Criar e manter a conta, agendar, conversar e avaliar: execução do contrato (art. 7º, V).</li>
        <li>Cobrar a mensalidade dos profissionais e guardar os registros fiscais: execução do contrato e obrigação legal (art. 7º, II e V).</li>
        <li>Moderação, prevenção de fraude e segurança, como o limite de tentativas de login: legítimo interesse (art. 7º, IX).</li>
        <li>Conferir o CPF/CNPJ e o CRMV do profissional para o selo de verificado, protegendo os tutores de quem não pode exercer o serviço: legítimo interesse (art. 7º, IX).</li>
      </ul>
      <p>Não vendemos dados, não usamos ferramentas de análise ou de publicidade de terceiros e não fazemos perfis para anúncios.</p>

      <h2>3. O que fica visível para outras pessoas</h2>
      <p>
        O perfil do profissional (nome, foto, serviços, bairro, telefone, avaliações e as respostas dele a elas) é público. O nome e a foto de
        tutores aparecem na comunidade, nas conversas e para os profissionais com quem eles agendam. Os pets aparecem no
        seu perfil da comunidade, a menos que você os oculte. A ficha do pet só é vista pelos profissionais com quem você
        agenda, e a sua lista de favoritos só por você. O CPF/CNPJ e o CRMV do profissional só são vistos pela equipe Zoop. Nos grupos, seu nome, sua foto e suas mensagens aparecem para quem
        participa; grupos públicos aparecem na busca com nome, descrição e número de membros. Todos participam do grupo Avisos Zoop, em que só
        a equipe escreve e a lista de membros não aparece para ninguém.
      </p>

      <h2>4. Com quem compartilhamos</h2>
      <p>Somente com os fornecedores necessários para a plataforma funcionar, que tratam os dados em nosso nome:</p>
      <ul>
        <li>Render (hospedagem do site) e Neon (banco de dados);</li>
        <li>Stripe (cobrança da mensalidade dos profissionais);</li>
        <li>Mapbox (tempo de carro até o profissional) e OpenStreetMap/Nominatim (localização do bairro informado);</li>
        <li>Google (login com Google, só para quem usa o botão &quot;Continuar com o Google&quot;);</li>
        <li>BrasilAPI (consulta do CNPJ informado no cadastro do profissional em base pública da Receita Federal).</li>
      </ul>
      <p>
        Alguns desses fornecedores ficam fora do Brasil, com transferência internacional baseada nas cláusulas contratuais
        deles (art. 33). Dados também podem ser entregues por ordem judicial ou de autoridade competente.
      </p>

      <h2>5. Cookies e armazenamento no navegador</h2>
      <p>
        A Zoop não usa cookies de rastreamento. O navegador guarda apenas o necessário para manter você conectado (o token
        de acesso e o seu nome e foto para exibir no menu), apagados ao sair da conta. Nas páginas de entrar, de criar conta e
        de excluir a conta, o botão &quot;Continuar com o Google&quot; é carregado do próprio Google, que segue a política de
        privacidade dele.
      </p>

      <h2>6. Por quanto tempo guardamos</h2>
      <p>
        Enquanto a conta existir. Ao excluí-la, os dados pessoais são apagados ou anonimizados na hora: nome, e-mail, fotos,
        apresentação, telefone, endereço (inclusive o das visitas a domicílio), CPF/CNPJ e CRMV, ficha dos pets, favoritos, publicações, comentários, seguidores e notificações, e você sai de todos os grupos. Agendamentos passados,
        avaliações e conversas continuam no histórico da outra pessoa, com o seu nome trocado por &quot;Conta
        excluída&quot;. O texto e as fotos das mensagens que você enviou continuam visíveis para a outra pessoa e, nos
        grupos, para os membros; por isso, evite colocar dados pessoais nas conversas. Os agendamentos futuros são
        cancelados, e a mensalidade do profissional é encerrada no Stripe, que mantém os registros de pagamento pelo
        prazo exigido em lei.
      </p>

      <h2>7. Seus direitos</h2>
      <p>
        Você pode pedir confirmação do tratamento, acesso, correção, portabilidade, informações sobre compartilhamento e a
        eliminação dos dados (art. 18). A maior parte você faz no próprio site: edite o perfil a qualquer momento, baixe uma cópia dos seus dados ou exclua
        a conta em &quot;Privacidade e conta&quot;. Para o resto, escreva para <EmailDeContato />. Você também pode reclamar à
        Autoridade Nacional de Proteção de Dados (ANPD).
      </p>

      <h2>8. Segurança</h2>
      <p>
        O acesso é feito por conexão criptografada (HTTPS), as senhas são guardadas com hash e as fotos do chat e da
        comunidade só são entregues a quem pode vê-las. Se acontecer um incidente que possa causar risco a você, avisaremos
        você e a ANPD.
      </p>

      <h2>9. Crianças</h2>
      <p>A Zoop é destinada a maiores de 18 anos.</p>
    </DocumentoLegal>
  );
}
