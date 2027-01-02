## 0.9.137 - 2027-01-02

> Nada se perde, segunda parte: textos não salvos, chats, notas e atualizações

### Improved
- **Depois de uma falha ou de um fechamento forçado as abas voltam**, também as de arquivos salvos, com a mesma em primeiro plano.
- **Atualização:** se for interrompida, o ScreepT volta à versão antiga ou completa a nova. No último instante ainda pode parar com o link para baixá-lo de novo: seus dados permanecem.
- Salvar sobre um arquivo existente agora pergunta também para PDF, logs, notas e gravações, e o ScreepT avisa se outro programa alterou um arquivo.
- Abrir, salvar, formatar e substituir ficou mais rápido em arquivos grandes; abas, logs e janelas fechadas ocupam menos memória.

### Fixed
- **Textos nunca salvos** de uma aba nova podiam ser apagados no início seguinte, sem perguntar, se outra cópia do ScreepT fosse aberta nesse meio-tempo, se outro arquivo de configurações estivesse em uso ou se as configurações não pudessem ser gravadas.
- **Chat seguro:** as mensagens que chegavam enquanto você fechava o chat podiam se perder, mesmo mostradas como entregues; com mais de 200 mensagens em espera, nem todas eram mantidas; ao reabrir, podiam aparecer fora de ordem.
- **Chat seguro, privacidade:** a foto do perfil podia conter o local onde foi tirada. A que você já escolheu também é limpa.
- **Painel shell:** ao clicar de novo em Executar sem clicar no texto, o comando podia sair sem a última letra. As respostas a um programa que pergunta agora chegam a ele, uma só vez.
- **Imagens-chave:** gerar uma de novo com "sobrescrever" apagava a antiga antes de a nova estar pronta.
- **Segurança das atualizações:** um arquivo que não podia ser lido passava na verificação da sua impressão digital, e no início podiam ser carregados outros arquivos de programa da pasta. Agora só os verificados são usados.
- **Configurações:** o ScreepT não iniciava com o arquivo de configurações ausente ou danificado, ou depois de importar as de outra versão. Duas cópias abertas não apagam mais, uma da outra, entradas do vault e notas.
- **Formatar** podia alterar o texto em algumas linguagens (textos em várias linhas, yml, SQL, JSP...). Na dúvida, agora o deixa como está.
- **Base64** perdia emojis e acentos; cifrar ou decodificar um texto tirava espaços do início e do fim.
- **LogSearch:** `"-Xmx"` entre aspas escondia as linhas em vez de encontrá-las; algumas expressões com colchetes perdiam linhas.
- **Árvore de arquivos:** Excluir no menu do botão direito podia agir sobre o arquivo selecionado antes.
- **Notas rápidas, Markdown, macros, calculadora:** vários casos em que um texto se perdia ou o resultado estava errado.
- **Imagens:** a conversão em lote e a limpeza de metadados podiam substituir outros originais; TIFF com várias páginas e PSD transparentes.
- "Gerar aleatório" a partir de uma palavra muitas vezes não fazia nada. Com teclados estrangeiros, AltGr e uma letra podiam abrir uma ferramenta enquanto você escrevia.
- O fim de um arquivo escrito em uma única linha muito longa não trava mais o editor. Abrir um de 1 MB ainda é lento.

## 0.9.136 - 2027-01-01

> Chat seguro: respostas, reações, fotos preparadas, e ninguém precisa estar online ao mesmo tempo

### New
- **Chat seguro: responda a uma mensagem e reaja com um emoji.** Clique direito numa mensagem. Funciona também com o app Android; as versões antigas veem como texto.
- **Chat seguro: fotos e vídeos são preparados antes de sair**: menores se quiser, e sem o local, a data e a câmera.
- **Chat seguro: arquivos e convites esperam quem não está online** e saem sozinhos, também depois de fechar o ScreepT. Um arquivo ou uma mensagem em espera pode ser parado.
- **Como administrador (Windows) é possível arrastar arquivos do Explorador**, e as buscas por nome e por conteúdo e o filtro da árvore são mais rápidos em discos NTFS grandes.
- O título e um escudo no alto à direita mostram com quais permissões o ScreepT funciona.

### Improved
- Code Comparator funciona com Java 17 e posteriores.
- Chat seguro: muitas mensagens juntas já não bloqueiam a janela, e os arquivos de um chat salvo são lidos só quando necessário: menos memória.
- Chat seguro: os endereços antigos de quem muda muito de rede já não se acumulam, então a conexão é mais rápida.

### Fixed
- **Chat seguro, privacidade:** fotos HEIC, WebP, AVIF, TIFF e RAW podiam sair com o local onde foram tiradas. Agora são limpas, ou o ScreepT diz que não consegue. A limpeza volta sempre ativa para os próximos arquivos.
- **Chat seguro:** um arquivo se perdia se você fechasse o chat enquanto ele saía; os arquivos chegavam em outra ordem; um link longo deixava toda a mensagem ilegível; uma mensagem em espera saía mesmo depois de eliminada.
- **Chat seguro:** "Eliminar para todos" podia tirar outra mensagem com as mesmas palavras; uma reação podia passar para outra mensagem; uma resposta perdia a citação ao olhar outro chat.
- **Chat seguro:** um chat salvo que se danificou é reparado, sem perder o que chega depois.
- **Reiniciar e depois Cancelar** com arquivos não salvos reiniciava mesmo assim. Se você responder Não às permissões de administrador, o ScreepT volta como estava.
- **Os textos recuperados após uma falha** já não cobrem um arquivo alterado nesse meio tempo: abrem em uma aba própria.
- Image Studio: um JPEG danificado podia ser dado como limpo ainda com metadados.
- LogSearch: avisa quando um log UTF-16 é mostrado só em parte porque o disco está cheio, e apaga as cópias temporárias deixadas por uma falha.

## 0.9.135 - 2026-12-31

> Nada mais se perde: textos não salvos, chats, nomes e acentos

### New
- **Editor de arquivos: os textos não salvos voltam depois de uma falha.** A cada 30 segundos são copiados à parte, na pasta de dados do ScreepT do seu usuário (em texto simples, nunca as abas cifradas); um fechamento normal apaga as cópias. Segue a opção de salvamento automático dos arquivos temporários.
- **O LogSearch lê logs UTF-16** (PowerShell, SQL Server...), também enquanto crescem. A busca em arquivos também encontra textos em arquivos UTF-16.
- Um duplo clique em um PDF o abre no seu visualizador, se o visualizador de PDF e o Tesseract estiverem instalados.
- CreepT: as propriedades principais do formato de arquivo têm agora uma prova verificada por computador em Lean 4 (o projeto, não o código). Veja o paper no guia.

### Improved
- **Chat seguro: os chats novos são salvos neste PC desde o início**, cifrados, e o que você recebe é gravado na hora. Se um chat não salvo fosse perder mensagens, o ScreepT pergunta antes de fechar.
- Muito mais textos traduzidos em todos os idiomas e erros mais claros: quando falta internet, o chat e os plugins avisam.
- Textos difíceis ou impossíveis de ler no tema claro, caracteres chineses e japoneses mostrados como quadrados, nomes cortados com zoom de 125% ou mais.
- As perguntas perigosas (arquivos apagados para sempre, imagens-chave) têm Não como resposta pronta.

### Fixed
- **Salvar como** mudava o nome escrito (`app.properties` virava `app.txt`) e o editor acrescentava uma quebra de linha final que não existia.
- **Editor de arquivos:** digitação lentíssima com o mapa aberto; uma janela que nunca aparecia se um arquivo da última sessão não pudesse ser lido; nomes com vírgula perdidos dos arquivos recentes; o mesmo arquivo em duas abas.
- **CreepT:** interromper não parava os modos modernos; no Linux e no Mac nada acontecia a partir da segunda vez; a importação de um workspace cifrado não funcionava.
- **Em um idioma diferente do inglês, os dados podiam aparecer traduzidos:** células de uma planilha, nomes de arquivos, resultados de comandos.
- **Calculadora:** resultados errados em cadeias como 8-3-2, nas equações e na diferença entre duas datas.
- **Image Studio:** erros de memória com as fotos do celular, um filtro sempre preto.
- **Carregar configuração** aceitava qualquer arquivo e redefinia todas as opções.
- **Console:** acentos estragados em nomes e erros; Parar deixava o programa em execução.
- LogSearch: ao digitar, cada letra saltava para o resultado seguinte.
- Chat seguro: o nome da conta do Windows era proposto, e enviado aos grupos, como o seu nome.
- Markdown Viewer e Code Comparator (atualize os plugins): salvar um arquivo na codificação antiga do Windows estragava seus acentos.

## 0.9.134 - 2026-12-30

> Uma casa nova para o chat, notas em conjunto, Google Drive reencontrado

### New
- **Notas rápidas, workspaces dentro de workspaces.** Até quatro níveis, como pastas, escolhidos numa árvore, com os favoritos e os últimos usados no topo.
- **Notas rápidas, workspaces partilhados.** Várias pessoas escrevem nas mesmas notas através de uma pasta que todas veem (Google Drive, OneDrive, Dropbox, um disco de rede), sem dar nenhuma conta ao ScreepT. Funciona também sem ligação e junta tudo depois; se duas pessoas mudarem a mesma nota ficam os dois textos. Nessa pasta as notas são texto simples: quem a vê pode lê-las.
- Editor de ficheiros: workspaces favoritos, no topo do menu dos workspaces.
- Chat seguro: cópia de segurança e restauro de chaves, contactos, grupos e chats guardados num só ficheiro cifrado, o mesmo no PC e no Android.
- Chat seguro: confirmações de leitura, que se podem desligar.
- Chat seguro: quanto tráfego do dia foi usado no servidor, nas definições e antes de enviar um ficheiro. Política de privacidade a um clique.

### Improved
- **Chat seguro, servidor novo e muito mais rápido:** `https://chat.am-design-development.com/v1`, aberto a todos, com [código aberto](https://github.com/AlessioMoraschini/scpt-link-relay). Quem tinha o servidor do ScreepT passa para lá sozinho, qualquer outro endereço mantém-se. **Você e os seus contactos têm de usar o mesmo servidor: eles também têm de atualizar** (0.6.7 ou posterior no Android).
- Chat seguro: eliminar para todos funciona também com ficheiros e grupos. Uma chave nova pede uma palavra-passe com pelo menos 16 caracteres e mostra se é robusta.
- Os agradecimentos citam Agostino Buttarelli, amigo e primeiro verdadeiro testador do ScreepT.

### Fixed
- **Google Drive e outros discos que chegam tarde.** Se o disco não estiver pronto quando o ScreepT arranca, o workspace, os recentes e os ficheiros abertos já não se perdem: abrem-se sozinhos quando ele chega, mesmo que tenha mudado a letra ou o caminho de uma pasta partilhada.
- Chat seguro: um ficheiro enviado no preciso momento em que o outro lado devolvia a linha podia perder-se.
- Editor de ficheiros: a colagem em bloco volta a funcionar com Java 9 e posteriores.

## 0.9.133 - 2026-12-29

> Espaço para muito mais pessoas no mesmo servidor

### Improved
- **Chat seguro, linhas só quando são precisas.** Um chat que passa pelo servidor ocupa uma linha só enquanto escreves, envias um ficheiro ou um grupo tem novidades, e devolve-a após cerca de três minutos de silêncio. Antes, cada par de contactos com o ScreepT aberto mantinha uma, mesmo sem dizer nada. Continuas a ver quem está, a primeira mensagem depois de um silêncio pode demorar mais um ou dois segundos, e um ficheiro espera sozinho pela linha.
- **Grupos.** As novidades chegam também aos membros que nesse momento não têm linha, até através de um amigo comum.
- **Eliminar para todos** funciona também sem linha.
- Funciona com as versões anteriores: a linha só é libertada entre dois dispositivos que tenham ambos esta (0.6.4 no Android).

## 0.9.132 - 2026-12-28

> Sempre em contato

### New
- Chat seguro: escreva também para quem não está. Se o chat puder usar o servidor, suas mensagens esperam lá, seladas (ele não pode lê-las), e seu contato as encontra um instante depois de abrir o ScreepT, mesmo que seu PC já esteja desligado. São apagadas do servidor assim que chegam, no máximo após 30 dias. Ambos precisam desta versão (0.6.2 no Android), do servidor permitido para esse chat e de ter estado online juntos uma vez desde a atualização. Arquivos e grupos ainda precisam dos dois online, ou do relay do grupo.

### Improved
- Editor de arquivos: a fonte padrão volta a ser Consolas. Quem passou para a nova com a 0.9.131 a recupera; qualquer outra fonte fica.
- Chat seguro: cada mensagem diz onde está (ainda não enviada, no servidor, entregue), e um chat com mensagens à espera explica por quê e o que fazer, com um botão.
- O relay iniciado pelo ScreepT explica na sua janela o que é, como se usa e quem pode usá-lo, e mostra quantos chats passam por ele. Também tem limites por endereço: uma só pessoa não consegue enchê-lo.
- Chat seguro: não é mais preciso reconectar à mão. Ao abrir o chat, escolher um contato ou acordar o PC, as linhas que só parecem vivas são encontradas e refeitas em poucos segundos, mesmo que o outro tenha mudado de rede ou endereço. Sem tocar em nada, ele percebe sozinho em cerca de meio minuto (os dois precisam desta versão, e do servidor 0.1.4).
- Chat seguro: quando o servidor só deixa entrar quem tem o código de acesso (ainda está em desenvolvimento), o ScreepT avisa, com o lugar onde escrever o código e o que fazer sem ele. Se o servidor está ocupado, o chat espera em vez de cair.
- Chat seguro: o relay iniciado neste PC mostra os endereços para enviar, para a mesma rede e de fora, cada um com o seu botão Copiar. Com UPnP ativo, também pede ao roteador que abra a porta.
- A página inicial também tem um botão para o chat seguro.

### Fixed
- Chat seguro: dois contatos cuja linha caía no momento errado podiam procurar-se no servidor sem nunca se encontrar.

## 0.9.131 - 2026-12-28

> Tudo num relance

### New
- Chat seguro: chats e convites novos funcionam também fora de casa, inclusive com dados móveis. Primeiro vocês se conectam diretamente; se não der, o chat passa sozinho pelo SCPT Link Server, que nunca vê o que vocês escrevem. Para nunca usá-lo basta desmarcar uma caixa em Definições > Servidor. Os chats que você já tinha ficam como você os configurou. E quem tem um nome de usuário no mesmo servidor pode ser convidado pelo nome, sem copiar nada. Os nomes de usuário mantêm as maiúsculas.
- Chat seguro, Definições > Ligação: um botão inicia um relay neste PC, numa janela própria. Fica ligado até você fechá-la, mesmo sem o ScreepT, e nunca há mais de um.
- Chat seguro: quando uma conexão falha, ele diz por quê (chat fechado, redes diferentes, ninguém responde, convite sem validade, contato não reconhecido) e o que fazer. Também avisa quando um dispositivo da sua rede continua chamando sem estar nos contatos.
- Chat seguro: Configurações > Conexão mostra se o firewall deste PC deixa o chat entrar e o abre (ou remove as regras) com um botão, no Windows e no Linux (ufw, firewalld). Nada muda se você não pedir.
- Editor de arquivos, painel Estrutura (Alt+O): classes, funções e títulos do arquivo sempre ao lado do texto, com um filtro; segue o cursor. Também para JSON, XML e HTML.
- JSON e XML: o primeiro erro é sublinhado enquanto você escreve, com linha, coluna e motivo. No menu Texto: verificar, formatar e compactar numa linha.
- O ScreepT guia você desde o primeiro minuto: uma apresentação das melhores funções e depois um pequeno cartão na primeira vez que abre cada seção ou ferramenta. Com as setas percorre todas, da mais útil. Desativa-se no cartão ou nas Opções gerais.
- Ajuda, Ensina-me algo novo sobre o ScreepT: todas as funções que vale a pena conhecer por ordem de importância, com anterior e seguinte, prontas para experimentar.
- Novo tema ScreepT Neon, cyberpunk mas confortável: nas preferências da interface, com o seu próprio tema para o editor (screept-neon).

### Improved
- Menos memória enquanto trabalha: depois de um arquivo grande ou de uma pesquisa longa, o ScreepT devolve a memória ao sistema quando você faz uma pausa ou o minimiza.
- Menu Ajuda organizado: guia, licença e novidades juntos, depois as atualizações, e os registros num menu próprio. Página inicial, reinício e saída estão agora em Arquivo.
- Ir para o símbolo: reconhece melhor TypeScript e já não lista um "if" como função.
- Abrir um arquivo pelo menu de contexto do Windows é mais rápido, e com o launcher oculto há só uma janela de carregamento em vez de duas.
- Editor de arquivos: nova fonte padrão, um pouco mais cheia e suave (Source Code Pro se o PC a tiver), do tamanho do texto do Terminal do Windows. Quem usava a antiga passa para esta uma única vez; qualquer outra fonte fica.
- Editor de arquivos: o zoom mantém parado o texto sob o mouse; com o mouse em outro lugar, a linha do cursor.
- Ícones menores à direita da barra de menus.
- Vários arquivos abertos juntos pelo Windows com o ScreepT fechado vão para uma só janela.

### Fixed
- Windows: arquivos com um % no nome também abrem pelo menu de contexto.
- Ir para o símbolo: os nomes do arquivo já não são traduzidos.
- Editor de arquivos: uma aba fechada libera a sua memória; antes o texto ficava na memória até sair.
- Editor de arquivos: os números de linha já não mudam de tamanho depois de um zoom.
- Visualizador de Word, Excel e OpenDocument: legível também com os temas escuros, e as cores seguem o tema quando você o muda.
- Primeiro início: as boas-vindas podiam não aparecer.
- ScreepT Light: o botão principal das janelas tinha texto branco sobre branco.
- Atualizações: as licenças das bibliotecas que já não são usadas são removidas, e a lista corresponde à versão instalada.

## 0.9.130 - 2026-12-28

> Marcadores e alterações sempre à mão

### New
- Editor de ficheiros, marcadores: Ctrl+Shift+F2 remove todos, o clique direito na margem abre a lista com uma pré-visualização de cada linha, e parar o rato sobre uma bandeira mostra a posição e as teclas.
- Editor de ficheiros: F7 e Shift+F7 vão para a alteração seguinte e anterior desde a última gravação. Todas estas teclas podem ser mudadas em Texto, Atalhos de teclado.
- Mapa do documento: mostra as linhas alteradas com as mesmas cores do editor, atualizadas enquanto escreve, e os marcadores. A faixa ao lado resume todo o ficheiro: clique para saltar para o ponto.

### Fixed
- Os marcadores ficam nas suas linhas quando um ficheiro é lido de novo do disco; antes acabavam todos na primeira linha.
- Linux: pastas, ficheiros e páginas web abrem também em ambientes sem integração com Java, o painel de rede encontra o gateway sem netstat, o botão da pasta de arranque automático abre a certa, e o reinício como administrador, só para Windows, já não pode deixar o ScreepT meio fechado.

## 0.9.129 - 2026-12-28

> Voz e ditado, tudo no seu PC, e palavras mais claras sobre o que ainda é beta

### New
- Ditado: você fala e o ScreepT escreve, com pontuação, no editor de arquivos, nas notas rápidas e no chat seguro (Ctrl+Alt+Shift+Espaço).
- Leitura em voz alta com vozes naturais em sete idiomas, 17 para escolher: a frase é destacada, com pausa, salto, velocidade e volume em uma barra abaixo do texto.
- Vozes e modelos só são baixados quando você pede e depois funcionam sem internet: nenhum texto ou gravação sai do PC. É preciso a versão 2 do plugin TextToSpeech.
- Personalizar interface e ferramentas, Voz e ditado: voz, alto-falantes, microfone, volumes, testes e opções avançadas.
- Estúdio de voz (Plugins, Speech Plugin): transforme um texto em arquivo de áudio, escolhendo voz, velocidade e formato, ou gravações e vídeos em texto ou legendas (.srt), também vários arquivos seguidos. Mostra sempre em que ponto está e quanto falta, e o que já foi escrito não se perde.

### Improved
- Menu Preferências: as configurações do launcher têm um ícone próprio.
- Barra do editor de arquivos: o botão Base64 é tão grande quanto os outros e abre um menu para codificar ou decodificar.
- Painel da área de transferência: o texto usa a fonte e o tamanho da interface, em vez de uma própria maior.
- Menos memória: cerca de 80 MB a menos em repouso e muito menos depois de abrir e fechar muitos arquivos. As abas fechadas, o mapa do editor e a busca de arquivos por nome agora devolvem tudo o que usavam.
- Início mais rápido, sobretudo quando o ScreepT abre no editor de arquivos.
- Nova memória inicial padrão, 48 MB em vez de 128: cresce só quando necessário. Um valor escolhido por você não é alterado.
- Crypter e chat seguro dizem com mais clareza, antes do uso e na licença, que estão em beta, não verificados por especialistas independentes e sem garantia; o código está aberto no GitHub.
- O ícone do Creepter no menu vê-se bem também nos temas escuros.
- Launcher: os botões agora ficam em linhas iguais e simétricas, e as configurações de rede e proxy têm um botão com o nome.
- Launcher: os botões do ícone da área de trabalho e do menu Iniciar dizem o que fazem. Criam ou removem o atalho e, se for de outra cópia do ScreepT, passam-no para esta, assim nunca há mais de um (Windows).
- Opções genéricas e Personalizar interface e ferramentas têm à esquerda a árvore das seções; a busca filtra a árvore e a página enquanto você digita.
- "Personalizar gráficos" agora se chama "Personalizar interface e ferramentas", no menu e na janela: contém também as opções do editor e da voz. Suas configurações não mudam.
- Ditado: ruídos como (keyboard clicking) não são mais escritos, a menos que você peça nas opções. A velocidade de leitura das opções é aquela com que cada leitura começa.
- Ditado: diga "nova linha" ou "newline" para mudar de linha; as palavras podem ser alteradas nas opções, para cada idioma. Os ícones do alto-falante e do microfone ficam vermelhos enquanto funcionam.

### Fixed
- Um plugin instalado ou atualizado com o launcher oculto desaparecia após o reinício: agora o aplicativo sempre inicia com os plugins realmente instalados.
- Os arquivos abertos e fechados no editor ficavam na memória até fechar o ScreepT, e cada um deixava uma thread do sistema e a sua pasta em uso.
- Buscar arquivos por nome: fechar a janela agora interrompe a leitura da pasta.

## 0.9.128 - 2026-12-27

> Ícones novos, sons novos e um melhor corretor italiano, ligações e nomes mais seguros, e nenhum separador por guardar se perde em silêncio

### New
- Ícones renovados em toda a aplicação, da coleção livre Tabler.
- O Puppynoid tem gráficos, músicas e sons novos; o Snake e a calculadora têm imagens novas, e a aplicação sons novos.

### Improved
- Página inicial: os botões estão em cima e sempre visíveis. O assistente abre em baixo, cresce até aos botões e depois desliza (roda do rato, PgUp, PgDn).
- Corretor italiano: um dicionário muito mais rico, e as palavras com apóstrofo (l'amico, dell'acqua) são reconhecidas.
- As ligações nos documentos abrem apenas páginas, e-mails e documentos, nunca programas ou pastas de rede.
- Os nomes recebidos no chat seguro são limpos antes de serem mostrados; o relay tem limites de memória e emparelha bem as religações.
- As atualizações e o reinício usam o Java com que o ScreepT está a correr: não é preciso ter um instalado no PC.
- Guia completo em italiano; lista completa das bibliotecas e das suas licenças.

### Fixed
- Ao fechar o ScreepT, um separador novo nunca guardado podia perder-se sem perguntar.
- Calculadora: com o tema escuro não se liam as mensagens de erro; os textos também estão mais claros.
- Puppynoid: a janela era desenhada cortada, e o som podia parecer ligado estando desligado.
- A palavra-passe do proxy é dada apenas ao proxy.
- XML: a formatação mantém o texto misto e os espaços, e um ficheiro já não pode ler outros.
- Caminhos com espaços duplos, e scripts, ligações e terminal em Linux e macOS.
- Linguagens próprias: C++ e C# já não partilham o mesmo ficheiro.

## 0.9.127 - 2026-12-26

> As janelas abrem muito mais depressa, um tema claro junta-se ao escuro e desapareceram várias formas de perder uma nota ou escolher os ficheiros errados

### New
- **ScreepT Light**: o gémeo claro do ScreepT Dark, em Preferências > Personalizar gráficos > Estilo da interface. O predefinido não muda.
- Chat seguro: quem convida escolhe quanto dura o convite, de 10 minutos a 24 horas.

### Improved
- As janelas abrem muito mais depressa da primeira vez: editor, Creept, preferências, Image Studio, uso do disco. Minimizado, o ScreepT quase não usa o processador.
- Procurar em ficheiros: uma janela mais clara (o quê, onde, opções). A procura por nome responde enquanto a pasta é lida e avisa quando não encontra nada.
- "Guardar como" continua no novo ficheiro: as gravações seguintes vão para lá e o primeiro fica como estava. Um ficheiro aberto noutro separador não é substituído.
- Eliminar por extensão ignora maiúsculas: jpg também vale para JPG.
- O conversor multimédia e a barra inferior do editor leem-se melhor; foram traduzidos os títulos das janelas e muitos textos ainda em inglês.

### Fixed
- Notas rápidas: uma nota com certos caracteres colados da web desaparecia ao reiniciar; um ficheiro de notas ilegível é posto de lado em vez de ser substituído.
- Área de transferência: um texto que não se conseguia guardar perdia-se ao mudar de ficheiro.
- Procurar em ficheiros: os filtros podiam incluir ou saltar os ficheiros errados.
- Exportar um espaço de trabalho: se já não existia, era exportado o escolhido antes.
- Ficheiros zip: um ficheiro ilegível era saltado sem aviso.
- Chat seguro: quem convida através de um relay também o recorda, e os dois voltam a encontrar-se quando a ligação cai.

## 0.9.126 - 2026-12-26

> Arranca mais depressa e é mais fácil desde o primeiro minuto: a página inicial abre o que precisa, menus e opções falam claro e as palavras-passe erradas são explicadas

### New
- Página inicial: seis botões para escrever, abrir um ficheiro, procurar nos ficheiros, cifrar, abrir as suas palavras-passe e ler o guia.
- Menu Ficheiro: novo ficheiro, abrir, guardar e guardar como (Ctrl+O funciona em todas as páginas). As entradas de configuração estão agora nas Preferências, em Configuração (avançada).
- Cofre de palavras-passe: se ainda não tiver nenhum, a janela explica o que é e como criar o primeiro.

### Improved
- O ScreepT e o seu launcher arrancam muito mais depressa: no nosso PC de testes a janela fica pronta em cerca de metade do tempo.
- Launcher: as opções de arranque mostram só as importantes, as outras estão nas opções avançadas; a janela dos requisitos diz claramente se falta alguma coisa.
- Creept: antes de decifrar escolhe entre uma pasta e "só até fechar o ScreepT"; se falhar, a mensagem diz porquê (por exemplo, palavra-passe errada) e não fica nenhuma pasta vazia.
- Creept: as frases longas são aceites como boas palavras-passe; "Password1234" já não parece forte.
- Opções: nomes mais claros.
- Editor de texto: os ficheiros novos começam como texto simples; o campo da palavra-passe vazio já não é vermelho.

### Fixed
- As alterações a ficheiros decifrados só até fechar o ScreepT perdiam-se à saída sem aviso.
- Editor de texto: a palavra-passe podia ler-se no ecrã quando se chegava ao campo com o teclado.
- Abrir um ficheiro podia repor, no ficheiro de configuração, as opções tal como estavam no arranque do ScreepT.
- Editor de texto: um ficheiro que não se consegue ler (por exemplo, bloqueado por outro programa) é comunicado, em vez de abrir como separador vazio.
- Colar ficheiros na árvore pergunta antes de substituir os existentes; uma cópia incompleta é comunicada.
- Image Studio: guardar uma imagem mais pequena sobre uma maior deixava restos da antiga; à saída pergunta-se pelas imagens não guardadas.
- Abrir um ficheiro com o ScreepT em execução traz a sua janela para a frente, e depois de uma falha o ScreepT volta a abrir normalmente.
- Launcher: abrem-se os ficheiros com acentos ou % no nome; o Java escolhido à mão e o proxy são lembrados.
- Launcher: uma confirmação podia abrir atrás da sua janela; "Repor" não restaurava o garbage collector.
- Atualizações: se um ficheiro estiver em uso pode tentar de novo, em vez de ficar com uma atualização incompleta.
- Plugins: uma transferência podia falhar com o PC muito ocupado.
- As mensagens com várias linhas perdiam as mudanças de linha.
- A velocidade do leitor de texto voltava a 100 em cada arranque.

## 0.9.125 - 2026-12-26

> Ficheiros mais seguros: guardar, mudar o nome e eliminar já não pode perder dados, e o OneDrive já não provoca falsas perguntas de "ficheiro modificado"

### Improved
- Cofre de palavras-passe: refeita a janela dos botões amarelos: campos claros, progresso ao desbloquear, título e utilizador de cada entrada, pesquisa com setas e Enter.
- Editor de texto: ao guardar caracteres que a codificação do ficheiro não suporta, agora pergunta se deve usar UTF-8 em vez de escrever "?".
- Textos secundários mais legíveis em todas as janelas, com tema escuro e claro; os textos cortados em algumas janelas (limpeza de metadados, propriedades do ficheiro, esquemas de cores) aparecem agora por inteiro.
- Ao eliminar ficheiros na árvore é indicado quais não foi possível eliminar.

### Fixed
- Editor de texto: com o OneDrive e programas semelhantes a pergunta "ficheiro modificado, recarregar?" voltava mesmo sem alteração do conteúdo.
- Editor de texto: uma gravação falhada (por exemplo, com o disco cheio) podia perder o ficheiro e ser dada como concluída. O conteúdo antigo mantém-se agora até o novo estar totalmente escrito.
- Mudar o nome de um ficheiro alterando só maiúsculas e minúsculas podia eliminá-lo no Windows.
- Eliminar por extensão: um item vazio na lista eliminava todos os ficheiros; cancelar dava erro.
- Eliminar uma pasta já não segue ligações e junções para outras pastas.
- Editor de texto: aplicar as opções desligava o corretor ortográfico, e as palavras adicionadas ao dicionário perdiam-se em cada saída.
- Fechar a aplicação após um "guardar tudo" falhado já não perde em silêncio o texto não guardado.
- Após alguns erros a aplicação deixava de mostrar os seguintes.

## 0.9.124 - 2026-12-24

> Chat seguro refeito: uma única janela simples para pessoas e grupos, chats que podem ser eliminados, não lidos preservados e chats que sobrevivem a uma mudança de endereço

### New
- Chat seguro: clique direito num chat para o eliminar com tudo o que ele tem neste PC; num grupo, significa sair dele. Uma confirmação diz o que se perde.
- Chat seguro: mensagens não lidas ficam em negrito com um número na lista, também depois de fechar e abrir o chat; a janela mostra quando a pessoa foi vista pela última vez.
- Chat seguro: em cada acesso um aviso diz onde estão os dados neste PC e avisa que a mesma pasta contém também a tua chave privada. "O que contém?" explica ficheiro a ficheiro o que nunca deve ser eliminado.
- Chat seguro: nas definições podes exportar uma cópia da tua chave privada, depois de um aviso que explica como a manter segura. A cópia continua protegida pela sua palavra-passe.
- Chat seguro: até 6 pessoas ou grupos podem ficar no topo da lista, com uma estrela. Clique direito num chat > Adicionar aos favoritos.
- Chat seguro: os avisos sobre quem não está contactável dizem quando não há nada a fazer e quando é preciso um novo convite, com os nomes e também para os grupos. Com um servidor ou um relay nunca pedem um convite.
- Chat seguro: o guia também existe em italiano, e as mensagens que apareciam em inglês seguem agora a língua da aplicação, mesmo que mude com o chat aberto.
- Chat seguro: quando o endereço deste PC muda, és avisado e os teus contactos aprendem o novo sozinhos. Um novo convite a quem já conheces continua o mesmo chat, reconhecido pela chave.

### Improved
- Chat seguro: pessoas e grupos numa só janela e numa só lista, com botões claros; um único lugar aceita qualquer convite e as janelas abrem no tamanho necessário. O que poucos precisam está nas opções avançadas.
- Chat seguro: pedidos de entrada e votos dos grupos ficam visíveis no topo até responderes; um grupo sempre diz o que está esperando.
- Chat seguro: uma mensagem perdida com uma conexão interrompida é enviada de novo, nunca duas vezes.
- Chat seguro: o guia foi reescrito, curto e passo a passo, com o que fazer quando algo não funciona.
- O guia aberto a partir de uma janela tem o botão Maximizar (F11) e é maior; as imagens do chat seguro são maiores e mais nítidas.

### Fixed
- Chats de grupo: pedidos de entrada e de leitura das mensagens anteriores nem sempre chegavam aos outros, e por um relay os votos não se somavam.
- Chats de grupo: quem saía e voltava podia ficar sem ler nem as mensagens antigas nem as novas.
- Editor de texto: ao abrir um resultado da pesquisa no conteúdo dos ficheiros, a linha encontrada podia ficar a flutuar sobre os separadores e o resto da janela.
- Editor de texto: com uma cadeia muito longa numa só linha, como em muitos ficheiros JSON, uma seleção ou um resultado de pesquisa podia desenhar o texto sobre a árvore de ficheiros.

## 0.9.123 - 2026-12-21

> Novo: a união de PDF pode escrever o nome do arquivo em cada página e aceitar pastas inteiras; guias animados para o chat seguro

### New
- Editor de PDF, Unir: pode escrever o nome do arquivo de origem em cada página do resultado, em cima ou embaixo e à esquerda, centralizado ou à direita (ícones como no Word na janela de união).
- Editor de PDF, Unir: Adicionar... também aceita pastas e pega todos os PDF encontrados, com opção de incluir as subpastas. Um PDF que já está na lista nunca é adicionado duas vezes.

### Improved
- Chat seguro: o guia abre sozinho na primeira vez que você abre o chat e sua seção agora começa com quatro guias animados feitos com capturas reais (contato único, grupo, relay, SCPT Link Server).
- O visualizador do guia agora reproduz imagens GIF animadas.

## 0.9.122 - 2026-12-21

> Corrigido: bloqueio ao iniciar no Linux e macOS quando havia uma atualização disponível

### Fixed
- O arranque já não fica parado no carregador (98-99 %) no Linux e macOS quando há uma atualização do ScreepT ou de um plugin, ou o servidor de atualizações não está acessível: a verificação ao arranque já não bloqueia o thread da janela.

## 0.9.121 - 2026-12-20

> Novidades: SCPT Link Server opcional para o chat (escolhe-se por chat), uma secção de privacidade e mensagens que esperam pelos contactos offline

### New
- Chat seguro, SCPT Link Server (opcional): para cada chat escolhes entre “Só direto (peer to peer)”, o predefinido, e “Também através do SCPT Link Server”. A escolha tem uma explicação clara do que implica (quando funciona, o que o servidor vê, quanto tempo os dados ficam) e um ícone de aviso quando o servidor está ativo. O servidor deste site já está preenchido nas definições; nada lhe é enviado até um chat o usar. O servidor encaminha mensagens cifradas e nunca as lê; o teu endereço de rede é guardado apenas selado, legível só por quem autorizares, e esquecido ao fim de cerca de 10 minutos.
- Chat seguro: um nome de utilizador opcional (3-24 caracteres, o primeiro a chegar fica com ele) permite que os contactos autorizados te encontrem através do servidor. O nome é verificado no servidor assim que guardas as definições.
- Chat seguro: uma mensagem para um contacto offline fica à espera neste PC, aparece esbatida com uma faixa laranja e “Ainda não enviado”, e é mantida (cifrada) mesmo que feches o ScreepT; sai quando o contacto estiver online.
- Ajuda > Política de privacidade abre a política do site, e o guia tem uma nova secção, “Privacidade: o que sai do teu PC”.

### Improved
- Chat seguro: o título da janela mostra o teu nome público e a barra de estado avisa quando um contacto muda o dele. Um novo nome também é atualizado logo no servidor.
- Chat seguro: os ficheiros recebidos contam como não lidos, tal como as mensagens do chat aberto enquanto a janela está atrás de outras.
- Chat seguro: as conversas guardadas são escritas no disco a cada 30 segundos, por isso uma falha quase nada perde.

## 0.9.120 - 2026-12-19

> Novidades: nome e imagem no chat, notificações, apagar mensagens, vários plugins de uma vez

### New
- Chat seguro, Meu perfil: escolha o nome e a imagem que seus contatos veem. A imagem pode ter até 1 MB; uma maior é comprimida em JPEG automaticamente e a comprimida é usada. Seus contatos se atualizam sozinhos, a menos que você os tenha renomeado (deixe o nome vazio em Detalhes para voltar a seguir o deles).
- Chat seguro, notificações: com a janela em segundo plano o botão da barra pisca e uma pequena janela mostra quem escreveu; um ponto vermelho no ícone marca mensagens não lidas. Podem ser desativadas em Configurações.
- Chat seguro: a caixa “Sempre no topo” mantém a janela acima das outras.
- Chat seguro: você pode apagar suas mensagens, só para você ou para todos (em textos, e só enquanto o contato está online).
- Gerenciador de plugins: uma caixa em cada linha e “Aplicar selecionados” instalam, atualizam e removem vários plugins de uma vez. Cada plugin é tratado separadamente: o que falhar é avisado e os outros continuam. As alterações valem a partir da próxima inicialização.

## 0.9.119 - 2026-12-19

> Novidades: chat de grupo, um chat que se explica a si próprio e parece o ScreepT, uma paragem de emergência, um arranque mais rápido e robusto

### New
- Chat seguro, grupos (beta): até 8 pessoas, ponta a ponta, sem servidor pelo meio. O botão "Grupos..." do chat cria um grupo, convida por texto ou código QR, e entra-se através de qualquer membro. Cada alteração do grupo (quem entra, quem sai, mudanças de chave) é um evento assinado, por isso todos os membros veem o mesmo grupo. Quem entra pode pedir as mensagens anteriores: metade dos membros tem de concordar; os pedidos seguintes precisam de até 4 aprovações. Quem desmarcar "Manter este chat" sai do grupo e perde as mensagens, e voltar requer metade dos membros. Um grupo pode usar um relay (Detalhes > relay) para chegar a membros que nunca estão online ao mesmo tempo: guarda apenas eventos assinados, nunca chaves, mas é TCP simples, por isso vê quem lhe fala.
- As assinaturas de grupo são pós-quânticas: ECDSA P-256 e ML-DSA-65 (FIPS 204) em conjunto, ambas têm de ser válidas. O ML-DSA está escrito dentro do ScreepT, sem bibliotecas novas, e verificado com os vetores de teste oficiais do NIST; ninguém mais o reviu.
- Um botão "?" no chat abre a nova secção do guia "Chat seguro: como funciona a cifragem e como a usar", também no guia e no README.
- Paragem de emergência: mantenha Ctrl+Shift+Alt premido e carregue em F4 quatro vezes em 3 segundos para pedir ao ScreepT que termine. Um pequeno vigilante separado mostra a pergunta no estilo da aplicação e termina o processo se confirmar.

### Improved
- O chat tem um aspeto próprio, mais próximo da página inicial: cartões planos com uma faixa lateral do lado de quem escreveu, acento menta, avatares em quadrados arredondados, menos semelhante a um messenger.
- Mensagens como "é preciso estar online para receber ficheiros" aparecem como uma faixa colorida em baixo (vermelho para erros, âmbar para avisos, verde para concluído), que desaparece sozinha ou com a sua cruz, com cores misturadas no tema para se lerem em qualquer aspeto.
- Anexos: se o contacto não estiver online, o ScreepT avisa antes de abrir o seletor de ficheiros, e não depois de escolher um ficheiro.
- Contactos do chat: menu com botão direito com Detalhes e Remover contacto, cursor de mão nos botões e cursor de texto nos campos, e um contacto que muda de IP volta a ligar-se sozinho.
- A ferramenta escolhida para o arranque (Editor de ficheiros e afins) carrega antes de aparecer a página inicial; as janelas deixam de aparecer sem estilo por um instante ao abrir.
- O arranque em Linux e Mac é mais robusto: uma verificação acessória que falha deixa de bloquear o arranque.
- LogSearch: os campos de data mostram o formato com horas, minutos e segundos, e o filtro respeita-os.
- Editor de ficheiros: os separadores com PDF ou imagens recarregam quando o ficheiro muda no disco, e o editor é mais rápido com muitos ficheiros abertos.

### Fixed
- O cursor de "a carregar" podia ficar no ecrã depois de abrir o Crypter.

## 0.9.118 - 2026-12-18

> Novidades: chat seguro ponto a ponto (pós-quântico), formas e velocidades de animação no Image Studio, um Crypter com seis modos

### New
- Chat seguro (beta), em Various: duas pessoas falam diretamente, de ponta a ponta, sem nenhum servidor no meio. O primeiro contacto é um convite (texto ou código QR) com um número de segurança para comparar; depois o contacto é lembrado e volta a ligar-se sozinho. O handshake combina X25519 e ML-KEM-768 (pós-quântico). Os textos podem ter **negrito**, *itálico* e `código`, e um texto escrito enquanto o outro está offline é enviado quando ele volta. Funciona na mesma rede, por IPv6, com UPnP, ou através de um relay seu (`scpt crypt relay`) e um proxy SOCKS5 opcional. Os contactos ficam selados com a sua chave na pasta das chaves; as conversas só em memória. Não foi revisto por terceiros.
- CreepT > Keys... abre sozinho a janela do seu par de chaves e dos contactos, não só a partir do Crypter.

### Improved
- Seis modos à escolha: Seguro AES-256, Seguro AES-128, Maximum, Ultra, Chaves públicas e Personalizado. A imagem-chave agora é uma opção dos modos com senha («Com imagem-chave»), e os modos Legacy só aparecem quando há um arquivo antigo para abrir. Servem apenas para abrir arquivos antigos e avisam isso ao serem escolhidos.
- Os arquivos criptografados trazem um key commitment: um arquivo abre com uma única chave, e uma senha errada é recusada antes de descriptografar qualquer coisa. Arquivos criptografados por esta versão não abrem na 0.9.117 ou anterior; os de versões anteriores continuam a abrir.
- Pastas criptografadas arquivo a arquivo, e zips de arquivos criptografados, lembram nomes e número de arquivos: arquivos renomeados ou trocados voltam com o nome original, e os ausentes ou estranhos são apontados.
- Ao criptografar uma pasta, um aviso aponta os links que levam para fora dela: o que eles apontam também seria criptografado.
- Arquivos do programa que não são os assinados, ou sem assinatura, impedem o ScreepT de iniciar e a instalação de uma atualização, sem «continuar mesmo assim». As compilações do autor iniciam com a variável de ambiente SCREEPT_DEV.
- O modo Chaves públicas agora é pós-quântico: os novos pares de chaves combinam X25519 com ML-KEM-768 (o padrão pós-quântico do NIST, FIPS 203), e depois AES-256-GCM e ChaCha20-Poly1305 como antes. Onde: Crypter, modo Chaves públicas, botão Keys... As chaves novas são híbridas por si. As chaves feitas por versões anteriores mostram "Post-quantum protection: off" e um botão Add post-quantum protection: ele cria uma nova chave pública para dar a quem lhe envia arquivos; os arquivos já recebidos continuam a abrir e uma cópia datada do arquivo de chaves antigo fica na mesma pasta. Um arquivo só é híbrido se todos os destinatários tiverem uma chave pós-quântica (a janela avisa antes de criptografar). Arquivos e chaves com a parte pós-quântica não abrem na 0.9.117 ou anteriores. Os modos com senha não precisam de nada: usam apenas criptografia simétrica.
- Image Studio, animações: cada secção pode ter a sua forma (cosseno, seno, linear, degraus, hipérbole, raiz, quadrado, dente de serra) e velocidade (de x 1/4 a x 4), com um pequeno gráfico de como o efeito se move ao longo do ciclo. Em Psicodelia a forma é a velocidade da rotação.
- Image Studio, exportar: ao lado de Exportar, uma lista escolhe Imagem ou Animação. A janela da animação mostra uma caixa por secção, marcada onde há algo definido, com o tamanho estimado do ficheiro. O botão Exportar animação deixou de existir: já não é preciso ter uma animação ativa para a exportar.
- Image Studio, Psicodelia: o antigo controlo Strength chama-se agora Opacity, e um novo controlo Distortion reduz cada distorção (forma, curvatura, torção, ondas, zoom, RGB split) a partir do máximo: a 10 % têm um décimo do seu tamanho.
- Image Studio, pré-visualização: uma lista Rápida / Equilibrada / Nítida decide quando e com que detalhe chega a primeira vista. Com imagens grandes cada alteração mostra logo um rascunho e depois a imagem completa; o tamanho do ficheiro só é estimado quando a imagem está pronta.

### Fixed
- Uma criptografia interrompida podia deixar um arquivo truncado que parecia criptografado. Agora o resultado só recebe o nome quando está completo.
- Os dados ocultos numa imagem deixavam marcas visíveis ao comparar várias imagens feitas com a mesma senha. As imagens feitas por versões anteriores continuam a abrir.
- No Image Studio a animação parava ao mostrar a imagem em ecrã inteiro. Agora continua a mexer-se.

## 0.9.117 - 2026-12-16

> Correções: notas de versão após uma atualização, plugins na verificação de autenticidade, o botão Vault no seu lugar

### Improved
- O botão Vault fica ao lado do campo de senha, junto ao gerador de senhas, no Crypter e no File Editor. Já não está dentro do gerador.
- Quando a lista de plugins é recusada por não estar assinada, a mensagem diz isso.

### Fixed
- As notas de uma nova versão não eram mostradas depois de uma atualização. Agora aparecem uma vez, após a verificação de atualizações no arranque.
- As bibliotecas instaladas pelos plugins faziam a aplicação aparecer como alterada na verificação de autenticidade. Agora são listadas à parte.

## 0.9.116 - 2026-12-16

> Novo: um cofre de senhas, um visualizador office, um reprodutor de mídia mais completo e atualizações assinadas

### New
- Cofre de senhas (Ferramentas, Alt+Shift+V): logins, senhas, notas e imagens chave em um cofre cifrado aberto com uma frase mestra, com exportação e importação. Os campos de senha têm um botão para preenchê-los a partir dele.
- Visualizador office (Ferramentas, Alt+Shift+F, ou como aba do editor): lê docx, odt, xlsx e ods, edita csv e tsv. Quebra de linha automática para documentos.
- Reprodutor de mídia: fila, repetição, velocidade, controles em tela cheia, volume com a roda do mouse e exportação de um trecho escolhido com um controle de intervalo.
- As atualizações automáticas só são instaladas se forem assinadas pelo autor do ScreepT.
- Ajuda > Verificar se esta cópia é autêntica: compara os arquivos do programa com a lista assinada pelo autor, para notar arquivos alterados ou corrompidos.

### Improved
- O gerador de senhas aberto a partir do cofre, do editor de arquivos ou do Crypter tem um botão Inserir que preenche o campo.
- Crypter: os arquivos decifrados temporários ficam na sua pasta de dados privada em vez da Área de Trabalho, e são sobrescritos antes de serem apagados.
- Novos atalhos: Reprodutor de mídia Alt+Shift+A, Conversor de mídia Alt+Shift+B, Uso de disco Alt+Shift+G. Novos ícones para LogSearch, cofre de senhas e Key Image Vault.

### Fixed
- Crypter: uma operação com vários arquivos podia ser dada como concluída mesmo se alguns falhassem. Os arquivos com falha agora são listados.
- A importação de uma imagem chave que não fosse PNG não funcionava.
- As notas da versão podiam aparecer de novo para uma versão mais antiga que a última vista.

## 0.9.115 - 2026-12-16

> Novo: uma nota de segurança para cada modo do Crypter, os arquivos gerados à mão e um uso de disco que se atualiza sozinho

### New
- Crypter: cada modo tem uma nota de segurança de 1 a 10 (camadas de cifra, hash da senha, imagem chave, ocultar em uma imagem). Os modos vão do mais forte ao mais fraco, uma senha fraca baixa a nota e a aba Guia explica a escala.
- Crypter: nova aba Arquivos gerados com as pastas criadas por Creept e DeCreept nesta sessão. Clique direito para abrir um arquivo descriptografado no ScreepT ou a sua pasta como área de trabalho, ou para abrir descriptografado no editor de arquivos um .scpt protegido por senha (ao salvar ele é criptografado de novo). Dali os arquivos podem ser arrastados para as duas listas.
- Uso de disco: arquivos e pastas criados ou excluídos são detectados com a janela aberta, e uma barra no topo mostra o espaço usado e livre de cada disco.
- Um botão ao lado do campo de senha, no Crypter e no editor de arquivos, abre o gerador de senhas.

### Improved
- Crypter: listas separadas para os arquivos a criptografar (esquerda) e a descriptografar (direita); guia, saída, dicionário de imagens, prévia e log são abas no centro.
- Crypter: ao terminar, os resultados aparecem no ScreepT, sem abrir o gerenciador de arquivos. Creept lembra a última pasta de destino, DeCreept nunca. Acabou o aviso a cada arquivo adicionado.
- Uso de disco: progresso da varredura e porcentagens das pastas mais claros.

### Fixed
- Abrir um diálogo de arquivos podia deixar o tema escuro aplicado pela metade.
- Editar no editor de arquivos um arquivo criptografado com quebras de linha do Windows podia partir as linhas ao salvar.

## 0.9.114 - 2026-12-16

> Melhorado: pergunta compacta antes de instalar uma atualização

### Improved
- A pergunta sobre fazer uma cópia da instalação atual antes de uma atualização é agora compacta e em várias linhas, em vez de uma linha tão larga como o ecrã.

## 0.9.113 - 2026-12-15

> Corrigido: as atualizações e as transferências de plugins já não ficam nos 100%

### Improved
- As janelas de transferência mostram o progresso real: texto "Downloading..." e uma barra que acompanha os bytes recebidos, nunca a 100% antes de o ficheiro estar completo.
- As ligações ao servidor de atualizações desistem ao fim de 30 segundos em vez de esperar para sempre (VPN, proxy).

### Fixed
- Ao atualizar o ScreepT ou um plugin, por vezes ficava-se nos 100% até fechar à mão a janela de progresso.
- Uma transferência falhada ou interrompida é comunicada como erro e o ficheiro parcial é apagado, em vez de parecer concluída.
- Ao instalar um plugin cujo checksum não pode ser verificado: "Não" cancela agora a instalação e "Sim" instala (era ao contrário).
- Um ficheiro de plugin acabado de verificar podia ficar bloqueado no Windows e não ser substituído por uma atualização.
- As mensagens "servidor inacessível" e "atualizações indisponíveis" voltam a ser mostradas ao transferir uma atualização.

## 0.9.112 - 2026-12-13

> Novidade: anime as suas imagens e exporte-as em GIF ou vídeo

### New
- Image Studio: Animar em Recorte, Ajustes, Efeitos, Filtros, Psicadelismo, Rodar e espelhar, Moldura e texto, com pré-visualização em direto.
- Image Studio: Exportar animação guarda um GIF, ou um vídeo (MP4, MKV, MOV, WebM, AVI) com o plugin de formatos multimédia e o FFmpeg. Escolha as animações, a duração, as imagens por segundo e o tamanho, com o peso estimado.
- Image Studio: arraste o painel lateral para o alargar, recolha-o numa faixa e volte a abri-lo.

### Improved
- Ao guardar ou exportar sobre um ficheiro existente pode substituí-lo, usar um novo nome numerado ou cancelar.
- Os avisos de um plugin são mostrados antes de o descarregar ou atualizar.

### Fixed
- Leitor multimédia: os vídeos grandes já não ficam numa imagem parada enquanto se ouve o som (atualize o plugin de formatos multimédia para a 1.0.1).
- Image Studio: as listas e os campos já não aparecem cortados no painel lateral.
- Image Studio: exportar e guardar já não respondem "ficheiro não encontrado" para um nome novo.
- Modo escuro: os textos já não ficam escuros depois de abrir uma vista HTML.

## 0.9.111 - 2026-12-13

> Novo: um leitor e um conversor multimédia em lote

### New
- Leitor multimédia (Ferramentas > Leitor multimédia, ou como separador do editor de ficheiros): reproduzir, pausa, avançar, volume, ecrã inteiro, arrastar e largar.
- Conversor multimédia: um ou vários ficheiros para outro formato, com progresso e cancelamento; os originais nunca são substituídos.
- Incluídos: os formatos que o Java conhece (WAV, AIFF, AU, MIDI, GIF animado e imagens comuns).
- MP4, MKV, WebM, AVI, MOV, MP3, FLAC e outros chegam com o plugin Formatos multimédia (FFmpeg), publicado à parte.

## 0.9.110 - 2026-12-13

> Psicodelia e anular/refazer no Image Studio, uma barra de ferramentas que segue o separador ativo e o OCR novamente a funcionar

### New
- Image Studio: secção Psicodelia (modos Classic e Nerd): caleidoscópio, mandala infinita, túnel, vórtice, líquido, bolhas de vidro e dobras fractais, com controlos ao vivo, Animar e Surpreenda-me.
- Image Studio: anular e refazer as alterações (Ctrl+Z, Ctrl+Y ou Ctrl+Shift+Z, e dois botões).

### Improved
- Editor: a barra de ferramentas segue o separador ativo: os separadores de visualizador mantêm só as funções úteis ali, e Imagem para texto e PDF para texto partem do ficheiro mostrado.
- Image Studio: filtros mais rápidos.

### Fixed
- Imagem para texto e PDF para texto (OCR) não funcionavam.
- Menu Plugins: é preenchido antes de abrir.
- Os separadores de visualizador já não mostram a faixa dos números de linha.

## 0.9.109 - 2026-12-13

> Localizar e substituir numa única ferramenta com os resultados visíveis no mapa e um histórico em separadores, um CreepT mais arrumado, um LogSearch mais rico e só tamanhos das pastas no uso do disco

### New
- Uso do disco: "Só tamanhos das pastas", apenas a árvore com o tamanho de cada pasta e subpasta.
- Uso do disco: uma pasta que contém outras já analisadas reutiliza os tamanhos; uma já incluída é mostrada na árvore.
- Editor: Localizar e substituir no arquivo atual, numa única ferramenta: cada ocorrência é destacada no mapa do documento, que abre sozinho. As linhas com ocorrências ficam coloridas no mapa e as marcas ao lado mostram onde estão em todo o arquivo: um clique leva até lá.
- Editor: "Mostrar resultados no painel" lista as ocorrências do documento atual ou de todos os abertos, agrupadas por arquivo abaixo do editor; um clique leva ao ponto. Substitui a janela Localizar tudo.
- LogSearch: seleção livre de texto com o rato (parte de uma linha ou várias linhas, duplo clique para a palavra), sobre as linhas destacadas; Ctrl+C copia o texto selecionado.
- LogSearch: clique direito na seleção para a pesquisar, excluir as linhas que a contêm ou dar-lhe uma etiqueta de cor (6 cores, nas duas vistas).
- LogSearch: copiar as linhas com os seus números.
- LogSearch: pesquisas recentes com a seta para baixo ou um clique na lupa.
- Editor: cada pesquisa mostrada no painel de resultados fica como separador: pode fixá-lo, mudar-lhe o nome ou fechá-lo para ter vários resultados à mão. O histórico dura enquanto o ScreepT está aberto: os ficheiros temporários são apagados ao sair e os resultados de documentos decifrados nunca são gravados no disco.

### Improved
- Atualizadas as bibliotecas de terceiros com problemas de segurança conhecidos (jsoup, Rhino).
- CreepT: painel mais claro e compacto: secções com título, Creept à esquerda e DeCreept à direita com o que falta em cada um, painéis laterais em caixas, cores que seguem o tema escolhido.
- Editor: o mapa do documento aberto por uma pesquisa fecha-se com a janela de pesquisa ou com o painel de resultados; um mapa aberto por si mantém-se.

## 0.9.108 - 2026-12-11

> Uso do disco mostra em segundos o que enche os seus discos, o ScreepT fala a sua língua e o editor adapta-se a qualquer largura de janela

### New
- Uso do disco (Ferramentas > Uso do disco): os ficheiros mais pesados das pastas ou discos escolhidos enquanto a análise decorre, o espaço por tipo de ficheiro, as pastas por tamanho, pesquisa por nome e eliminação definitiva dos ficheiros selecionados. As pastas também se adicionam arrastando-as.
- Velocidades do Uso do disco: Básica, Equilibrada, Rápida e Ultra. Com direitos de administrador o Ultra lê discos NTFS inteiros diretamente da MFT: um C: completo em cerca de 6 segundos, mesmo com o disco frio. Velocidade da análise atual, última, média e máxima, em ficheiros/s ou bytes/s.
- Esconder numa imagem: os dados grandes demais para a imagem podem ser distribuídos, após confirmação, por várias cópias dela (todas são necessárias para os recuperar).
- Seletor de idioma no launcher: abre no idioma escolhido no ScreepT e a escolha vale para ambos.
- A licença e as condições de utilização são mostradas no idioma escolhido (prevalece o texto em inglês), com a escolha do idioma na janela de aceitação.
- Notas de versão no idioma escolhido, a partir da versão 0.9.98.
- Barra da árvore de ficheiros: menus de área de trabalho, ordem e vista, bloqueio e filtro. Por predefinição os ficheiros mais recentes aparecem primeiro.
- Ctrl +, Ctrl - e Ctrl 0 alteram o zoom do editor.

### Improved
- O File Editor adapta-se à largura da janela: as barras passam para outra linha em vez de serem cortadas.
- Em janelas estreitas os detalhes de memória e Java da barra de menus ocultam-se e voltam assim que couberem.
- Muitos mais textos da interface e do launcher estão traduzidos.
- O tamanho da interface é Small por predefinição, também para quem ainda estava em Medium. Mini, Big, XXL e Custom mantêm-se.
- "Remove spaces" passa para Ctrl+Alt+-.

### Fixed
- Os textos em chinês já não mostram uma barra invertida a mais.
- Opções do launcher: os botões já não se sobrepõem nos idiomas mais longos.
- Árvore de ficheiros: as pastas abertas e a seleção são restauradas corretamente.
- Sem marca nos ficheiros sem quebra de linha final nem na linha do BOM.

## 0.9.107 - 2026-12-10
> Ajuda onde estás: um "?" que abre exatamente a página certa do guia, um how-to para cada comando scpt e chaves públicas mais claras

### New
- Um "?" azul ao lado do pionés (ou F1) abre a parte do guia sobre a página onde estás; as janelas de ferramentas têm o seu próprio. Esc fecha-o.
- How-to da linha de comandos: uma página para cada comando scpt, com opções e exemplos que podes copiar; em Help > Command line (scpt) ou no "?" da Shell.
- Chaves públicas: "Restaurar do backup..." repõe no lugar uma chave privada guardada numa cópia de segurança, "Abrir no sistema de arquivos" mostra a pasta dela e uma caixa explica como a manter segura.

### Improved
- CreepT: escolhe primeiro o modo e só aparece o que ele precisa: "Keys..." com Public keys, sem palavra-passe só com a key image, "Key password" para abrir os ficheiros que te enviaram.
- A janela Keys tem três passos e diz quem vai poder abrir o próximo ficheiro; podes assinalar várias pessoas.
- Campo da palavra-passe do CreepT legível com o tema escuro e com o claro; a linha da robustez fala como o Password Generator, Mr. Robot incluído.
- Tradução italiana do Password Generator, do Hash Checker, das linhas de estado do CreepT e das mensagens de Keys.
- Key Image Generator: tipos de imagem legíveis, textos mais claros. Image Studio: "Before" passa a ser "Original". Os botões da linha de comandos dizem o que alteram no PATH.

### Fixed
- Cabeçalho da Shell: "Interativo" já não se sobrepõe à lista e, no modo interativo, os botões ficam juntos à esquerda.
- Search in files: as etiquetas seguem o idioma do ScreepT, não o do Java.
- Textos cortados no Image Studio, no Hash Checker e nos botões do CreepT.
- scpt hash -c lê ficheiros de checksum guardados pelo PowerShell (UTF-16); o exemplo de scpt log --help tem os argumentos pela ordem certa.

## 0.9.106 - 2026-12-08
> O editor cresce: vários cursores, macros com nome, impressão, as tuas próprias linguagens, marcadores e atalhos que podes alterar

### New
- Vários cursores: Ctrl+Shift+click acrescenta um cursor; escrever, colar, Backspace, Delete, Enter e as setas funcionam em todos, Esc volta a um só. Alt+N seleciona a ocorrência seguinte da palavra selecionada, para escreveres em todas ao mesmo tempo (um Ctrl+Z anula).
- Macros com nome: Ctrl+F9 grava, F9 executa a última; Text > Macros... guarda-as com um nome, executa uma N vezes (um único Ctrl+Z anula), atribui-lhe uma tecla ou elimina-a.
- Text > Insert numbers...: 1, 2, 3... (primeiro número, incremento, linhas por número, base 10/16/8/2, zeros à esquerda) numa seleção em coluna (Alt+drag), nos cursores ou nas linhas selecionadas.
- Impressão: Ctrl+P (ou Text > Print...) imprime para uma impressora ou para PDF, preto no branco com as cores da linguagem, também com o tema escuro.
- Linguagens do utilizador: Text > User languages... define a tua própria linguagem (extensões, dois grupos de palavras-chave, comentários de linha e de bloco, cadeias de texto); os ficheiros com essas extensões abrem com ela, Apply to this tab usa-a no texto atual.
- Marcadores: um clique na margem ou Ctrl+F2 marca uma linha com uma bandeira azul, F2 / Shift+F2 saltam para o seguinte / anterior.
- Localizar tudo: a janela Find lista todas as ocorrências com a respetiva linha; duplo clique ou Enter leva-te lá. Ir para símbolo: Ctrl+Shift+O lista as funções, classes e títulos do ficheiro.
- Text > Keyboard shortcuts...: altera as teclas das ações do editor; mantêm-se depois de reiniciar.

### Fixed
- Tipos de ficheiro: .asm abria como assembler 6502, .json como JSON com comentários e .yml como Dockerfile; agora 6502 é .a65, JSON com comentários é .jsonc e Dockerfile é .dockerfile (ou o ficheiro chamado Dockerfile)
- Ctrl+Del (limpar o texto) também apagava o resto da linha no editor
- Copiar e colar: quando outro programa mantinha a área de transferência ocupada, a cópia podia falhar com um erro; agora volta a tentar durante um momento

## 0.9.105 - 2026-12-07
> Uma linha de comandos para o ScreepT: scpt <tool> pesquisa ficheiros e logs, encripta, edita imagens e cria palavras-passe a partir de qualquer terminal; o arranque no início de sessão passa a funcionar em Linux e macOS

### New
- Linha de comandos: scpt <tool> [options] executa as ferramentas do ScreepT a partir de qualquer terminal, sem abrir a janela. scpt --help lista as ferramentas, scpt <tool> --help explica uma. Ferramentas para já: scpt search (pesquisa em ficheiros, o motor de Search in files), scpt log (pesquisa num ficheiro de log enorme por palavras, nível e dias, o motor do LogSearch), scpt pass (palavras-passe aleatórias e robustez de palavras-passe), scpt crypt (encriptar e desencriptar com o motor do Crypter: palavra-passe escrita num pedido oculto, nunca no comando; chaves públicas, key image, esconder numa imagem), scpt image (editar, converter e limpar imagens com o motor do Image Studio: redimensionar, filtros, remoção de metadados sem perda de qualidade), scpt hash (md5, sha1, sha256, sha512 no formato do sha256sum, com verificação), scpt text (conversões de maiúsculas/minúsculas e de identificadores, base64), scpt path. Guia: 2.18.
- Adicionar scpt ao PATH a partir da shell: o novo botão de consola no cabeçalho da janela da shell (e do painel da shell) abre a janela Command line com Add to PATH, Update PATH, Remove from PATH e o guia. O mesmo a partir de um terminal: scpt path add|remove|status. Windows: PATH do utilizador (sem direitos de administrador); Linux e macOS: ~/.local/bin/scpt. Os terminais do ScreepT já têm o scpt.

### Improved
- screept-search passa a ser scpt search (os lançadores screept-search.bat e screept-search.sh são substituídos por bin/scpt.bat e bin/scpt).

### Fixed
- Arranque no início de sessão em Linux e macOS: o ScreepT agora arranca através do seu próprio ScreepT.sh com uma entrada do teu utilizador (pasta de arranque automático ou LaunchAgent), sem precisar de direitos de administrador; antes tentava escrever em /etc/init.d, o que não tem qualquer efeito num computador de secretária
- Compactar uma pasta em zip (ferramentas do updater, release): uma pasta vazia deixava o ficheiro zip bloqueado no Windows, e a janela de progresso podia de vez em quando bloquear a ferramenta

## 0.9.104 - 2026-12-06
> Modelos à mão: Ctrl+T abre um painel pesquisável junto ao cursor, Ctrl+Shift+T guarda a seleção como modelo

### New
- Painel de modelos: [Ctrl + T], o botão Templates ou clique direito > Insert template abre um painel junto ao cursor. Escreve para filtrar (nome, iniciais ou texto), setas para navegar, Enter ou clique para inserir. Uma pré-visualização mostra o modelo e os usados mais recentemente aparecem primeiro.
- [Ctrl + Shift + T] ou clique direito > Save selection as template: escreve um nome e prime Enter. Mudar o nome (F2), eliminar, editar num separador, importar um ficheiro e abrir a pasta no mesmo painel, sem caixas de diálogo.
- Variáveis de modelo: ${cursor} posiciona o cursor, ${selection} envolve o texto selecionado, e ainda ${clipboard}, ${date}, ${time}, ${datetime}, ${file} e ${user}. As linhas inseridas mantêm a indentação da linha.
- Palavras-atalho: escreve por exemplo "html", prime [Ctrl + T] e Enter substitui a palavra pelo modelo correspondente.

### Improved
- A antiga janela de gestão de modelos foi substituída pelo novo painel.
- O guia italiano está atualizado em relação ao inglês.
- Registo de logs mais rápido e interior mais leve: código não utilizado removido das bibliotecas comuns, tradução da interface dividida em partes mais pequenas e totalmente testadas.

### Fixed
- Tratamento de Esc nas pequenas janelas popup: qualquer tecla libertada fechava-as, agora só Esc o faz.
- O popup de pré-visualização CRLF do editor podia fechar-se sozinho ao mover o rato e deixava listeners para trás a cada abertura.
- Duplicar a linha na última linha de um ficheiro produzia "abcabc"; duplicar para cima várias linhas selecionadas inseria-as dentro da seleção.
- Ícones transparentes ficavam pretos em algumas caixas de diálogo.
- Arrastar a janela de progresso da atualização ignorava o segundo monitor.
- Monitorização de ficheiros: ficheiros novos comunicados várias vezes, eliminações na pasta do Key Image Vault ignoradas, falha quando a pasta monitorizada não existe.
- A pesquisa por nome de ficheiro parava em pastas ilegíveis; os ficheiros de definições com comentários perdiam as chaves recém-adicionadas ao serem guardados.
- Informações de hardware: memória da GPU com decimais mostrada de forma errada; sistemas x86_64 detetados como 32 bits.
- Ficheiro de log do updater autónomo escrito com o conjunto de carateres do sistema em vez de UTF-8; mensagens perdidas quando o logger falhava.
- Ajuda das opções: ao passar de uma opção com um cartão aberto para outra, o novo cartão podia ficar fechado.
- Propriedades do ficheiro: o hash de alguns ficheiros aparecia truncado, imagens enormes provocavam overflow no tamanho, datas futuras mostravam "now".
- Caixa de diálogo Find: a caixa "Mark All" não mostrava o estado inicial real.
- Cores de sintaxe: o negrito/itálico escolhido para um estilo sem tipo de letra próprio perdia-se sem aviso.
- Seleção em coluna (retangular): substituir uma seleção normal removia o texto errado, e sem nada selecionado surgia um erro.
- Gestor de plugins: fechar a janela enquanto um plugin estava a ser instalado fechava-a mesmo assim (a pergunta vinha depois); a coluna "Description" tinha o título "DeScreepTion"; o cabeçalho da tabela podia falhar quando a lista era reconstruída na mesma tabela.

## 0.9.103 - 2026-12-05
> Alt+F4 três vezes fecha o ScreepT mesmo quando bloqueia, a janela principal só aparece quando está pronta e as marcas de linhas alteradas são exatas em ficheiros Windows

### New
- Fecho de emergência: [Alt + F4] três vezes seguidas fecha o ScreepT mesmo quando já não responde (também na janela "Não está a responder" do Windows): os ficheiros temporários desencriptados são eliminados primeiro. Quando o ScreepT responde, é mostrada a habitual pergunta de fecho.
- Uma forma escondida de ouvir um tema de arranque novinho em folha na página inicial (consulta a lista de easter eggs).

### Improved
- Arranque: a janela principal só aparece maximizada quando está pronta, com um breve fade-in, em vez de uma janela pequena ou branca durante o carregamento.
- Marcas de linhas alteradas: depois de guardar, as marcas das alterações guardadas continuam visíveis, esbatidas, até à edição seguinte.
- Mais de 140 mensagens das caixas de diálogo (Image Studio, Quick Notes, gestor de plugins, árvores de ficheiros, monitor de ficheiros, configuração e outras) estão agora traduzidas em todos os idiomas.
- Janela principal, menu e arranque divididos em partes mais pequenas com os seus próprios testes: as mesmas funcionalidades, menos dependências escondidas.

### Fixed
- Editor de ficheiros: em ficheiros com fins de linha Windows, um espaço escrito no fim de uma linha marcava a linha seguinte como nova e podia acrescentar uma linha vazia ao guardar.
- Marcas de linhas alteradas: uma alteração entre duas linhas iguais era mostrada como uma linha nova, desviada uma linha.
- Pesquisa de ficheiros: no nome do ficheiro, agora só * e ? são carateres universais; pontos, parênteses e outros símbolos são procurados tal como são.
- "Replace spaces with tabs" já não acrescenta uma linha no fim do texto.
- Seletor de cores: o campo HSB desviava ligeiramente a cor (valores arredondados e uma vírgula decimal em alguns idiomas).
- A parte direita do título da janela acumulava espaços a mais e falhava com títulos curtos.

## 0.9.102 - 2026-12-05
> O editor de ficheiros mostra ao lado dos números de linha o que mudou desde a última gravação, compara o texto com o ficheiro guardado no JMeld e formata código em todas as linguagens comuns com uma tecla

### New
- Editor de ficheiros: a coluna dos números de linha marca as linhas alteradas desde a última gravação: azul para linhas modificadas, verde para linhas novas, uma marca vermelha onde foram removidas linhas. Funciona em todos os separadores de texto (não em ficheiros encriptados, visualizadores, modo tail e ficheiros com mais de 8 MB) e corre em segundo plano.
- Editor de ficheiros: "Compare with saved file" no menu do clique direito e na barra de ferramentas abre o JMeld com o ficheiro em disco e o texto do separador (aparece quando o plugin Code Comparator está instalado).
- Editor de ficheiros: o botão Format na barra de ferramentas e Ctrl+Shift+F formatam as linhas selecionadas, ou o texto todo, com um único anular: JSON, XML e HTML, SQL e PL/SQL, Java, JavaScript, C, C#, CSS e as outras linguagens com chavetas, Lua, Bash, Batch, Visual Basic e Delphi; Python, YAML e Markdown recebem uma limpeza de espaços e linhas em branco.
- Um curto som de arranque, gerado de novo a cada arranque (General Options > Startup sound, volume a partir do volume geral). Todos os outros sons da aplicação foram removidos.

### Improved
- Janela principal, arranque e editor de ficheiros reescritos em partes mais pequenas e documentadas: as mesmas funcionalidades, menos threads (uma thread de gravação automática em vez de duas) e entradas de menu que nunca ficam bloqueadas depois de um erro.
- Caixas de diálogo: as correções de Esc e de foco estão agora ativas em todas as caixas de diálogo do ScreepT; as mensagens informativas já não mostram um ícone de erro.
- Crypter: uma pasta inteira é comunicada como falhada quando qualquer um dos seus ficheiros falha (antes, só contava o último ficheiro); o motivo específico de um erro é conservado e mostrado.
- Puppynoid: os sons já não atrasam o jogo, e a definição do som já não se altera sozinha a cada novo nível.

### Fixed
- Editor de ficheiros: "Fechar tudo" depois de um "Cancelar" já não fechava; com dois painéis, a pergunta para guardar podia guardar o separador da frente e fechar o modificado, perdendo as suas alterações.
- Editor de ficheiros: uma abertura falhada podia associar o ficheiro ao separador da frente, pelo que uma gravação posterior escrevia por cima do ficheiro errado; o ícone do ficheiro nunca aparecia no primeiro separador; o olho do modo tail era copiado para todos os separadores.
- Editor de ficheiros: "Guardar como" com a substituição recusada mostrava um erro em vez de cancelar; a preferência de sintaxe era guardada com o valor anterior.
- Configuração: "Save current configuration as default", quando cancelado, movia na mesma a configuração para o ficheiro predefinido; recarregar e repor a configuração prosseguiam depois de um erro de leitura; o intervalo predefinido de gravação automática era de 5 milissegundos em vez de 5 minutos; um ficheiro de configuração com fins de linha danificados não podia ser carregado.
- Crypter: os nomes de ficheiros sem extensão ficavam com um ponto no fim, e as pastas com um ponto no caminho ficavam com nomes errados; o AES legacy aceitava uma palavra-passe vazia e encriptava com uma chave fixa: uma palavra-passe vazia é agora recusada ao encriptar (os ficheiros antigos continuam a abrir).

## 0.9.101 - 2026-12-05
> O LogSearch é até 15 vezes mais rápido, com um novo motor de expressões regulares e uma opção Speed de Base a Ultra: 2 a 6 vezes mais rápido do que o klogg em todas as pesquisas que medimos

### New
- LogSearch: caixa de seleção Speed no cabeçalho (Base, Balanced, Fast, Ultra) para escolher quanto do PC uma pesquisa usa; Ultra usa todas as threads, até 128, para processadores muito grandes.
- Search in files: no modo Terminal a janela tem o botão de maximizar na barra de título, e o terminal preenche o ecrã.

### Improved
- Motor do LogSearch: o texto é procurado em todo o bloco lido, 8 bytes de cada vez, e só as linhas que o contêm são verificadas; as expressões regulares sem parte fixa correm num novo motor que lê cada byte uma só vez, e alternativas como ERROR|WARN procuram cada palavra. Medido num log de 2 GB: 4 a 5 GB/s para texto (1,6 a 2,3 vezes mais rápido do que antes), 2 a 5 GB/s para expressões regulares (até 15 vezes mais rápido), 2 a 6 vezes mais rápido do que o klogg; os resultados são os mesmos de antes.
- LogSearch: as threads são reutilizadas entre pesquisas e os buffers de leitura estão limitados a um oitavo da memória, para que processadores muito grandes não fiquem sem memória.

### Fixed
- O ScreepT bloqueava quando Search files by name (ou um ficheiro aberto a partir de uma pesquisa) arrancava enquanto o editor de ficheiros ainda não estava carregado.

## 0.9.100 - 2026-12-04
> Search in files é mais rápido do que o ripgrep em muitos ficheiros e em ficheiros enormes, com um modo terminal dentro da janela, progresso e Stop em todo o lado e estatísticas de velocidade

### New
- Search in files: "Results in: Window | Terminal". Terminal abre a shell interativa do ScreepT dentro da janela (que cresce, e volta a encolher em Window) e executa lá a pesquisa com screept-search; a shell fica aberta para as pesquisas seguintes (a seta para cima altera a última, Help mostra todas as opções).
- Search in files: barra de progresso e Stop também no terminal; numa consola, screept-search mostra uma linha de progresso em baixo, e Ctrl+C imprime o que foi encontrado e a percentagem atingida.
- Search in files: estatísticas de velocidade como no LogSearch (média, mediana, melhor, pior, por tipo, incluindo as pesquisas no terminal) com um relatório HTML para partilhar.
- Calculator: modo Compound Interest (Mode > Accessories) com quatro níveis, gráfico, tabela ano a ano e sensibilidade.

### Improved
- Motor de Search in files: um ficheiro grande é dividido em partes pesquisadas por todas as threads ao mesmo tempo, leitura e contagem de linhas mais rápidas, as expressões regulares correm apenas nas linhas que contêm a sua parte fixa. Medido em 2 GB: um ficheiro enorme 1,4x mais rápido do que o ripgrep a partir da linha de comandos; 120 000 ficheiros pequenos 1,9x mais rápido.
- Search in files: o progresso segue os dados lidos (fluido também dentro de um ficheiro grande); uma pesquisa parada diz onde parou ("Interrupted at 47% with ...").
- screept-search: ajuda com secções e exemplos, --args-file, --no-progress, cores apenas numa consola real, arranque mais rápido.

### Fixed
- screept-search: ficheiros enormes com muitíssimas linhas correspondentes podiam ficar sem memória e ser deixados de fora sem qualquer erro; agora os resultados saem em partes e todos os problemas são comunicados (código de saída 2).
- As estatísticas de velocidade abriam atrás da janela de Search in files.
- Search files by name falhava quando o editor de ficheiros ainda não estava carregado.
- Calculator: conversões de base e de unidades com números grandes, decimais com vírgula, texto escuro no tema escuro.

## 0.9.99 - 2026-11-28
> O ScreepT é open source (Apache License 2.0), e Search in files corre a partir da linha de comandos à velocidade máxima

### New
- O ScreepT é open source sob a Apache License 2.0: podes usá-lo, estudá-lo, modificá-lo e partilhá-lo. Os textos estão em LICENSE.txt e NOTICE.txt na pasta do ScreepT; o nome e o logótipo continuam a pertencer ao autor.
- Termos de utilização: no primeiro arranque desta versão aceitas os novos "License and Terms of Use" (Help > License volta a mostrá-los).
- Search in files a partir da linha de comandos: screept-search.bat (Linux e macOS: screept-search.sh) na pasta do ScreepT pesquisa com todos os núcleos e sem limite de resultados, imprimindo file:line:column:text; -i, -w, -e (expressão regular), -g (filtro de ficheiros), -c, -l, --sort e --stats, ver --help.
- Search in files: Run in terminal executa a mesma pesquisa a partir da linha de comandos num terminal do ScreepT, com cores e os totais no fim; Enter executa-a de novo.

### Improved
- O terminal pode executar um programa em vez da shell, com a respetiva saída em direto e cores.

## 0.9.98 - 2026-11-27
> Crypter: chaves públicas, esconder numa imagem, modo Ultra e Argon2id em todo o lado

### New
- Crypter: modo "Ultra". A palavra-passe transforma-se na chave com Argon2id (256 MB de memória, o padrão moderno) e os dados são protegidos por duas cifras de famílias diferentes, AES-256-GCM e ChaCha20-Poly1305, cada uma com a sua própria chave.
- Crypter: camada ChaCha20-Poly1305 e derivação de chave Argon2id em Options... (Custom).
- Crypter: modo "Chaves públicas" para partilhar ficheiros sem partilhar uma palavra-passe. Keys... cria o teu par de chaves (a chave privada é guardada num ficheiro protegido pela tua palavra-passe) e guarda as chaves públicas das pessoas a quem envias ficheiros; cada uma delas abre o ficheiro com a sua própria palavra-passe.
- Crypter: esconde os dados encriptados numa imagem ("Ocultar em uma imagem" e "Picture..." por baixo dos controlos, memorizado). O resultado é um PNG de aspeto normal; sem a palavra-passe ninguém consegue encontrar os dados. Ao desencriptar, o PNG é reconhecido automaticamente.
- Editor de ficheiros: a encriptação de texto usa o motor autenticado (Argon2id + AES-256-GCM): a palavra-passe conta por inteiro, palavras-passe erradas e alterações são detetadas, as quebras de linha são mantidas e o bloco encriptado pode ser colado em qualquer lado. Os textos encriptados por versões anteriores continuam a ser desencriptados.

### Improved
- Crypter: duas linhas por baixo dos controlos dizem o que Crypt e Decrypt precisam neste momento (ficheiros, palavra-passe, key image, imagem, chaves), com o que ainda falta; para a desencriptação leem os ficheiros selecionados, por isso dizem que ficheiro precisa da key image ou da tua chave privada.
- Crypter: os modos Legacy agora só desencriptam ficheiros antigos (encriptar com eles é recusado, com indicação do motivo).
- Crypter: os modos Secure usam Argon2id (64 MB) em vez de PBKDF2: muito mais difícil de atacar, e os ficheiros abrem mais depressa. Os ficheiros mais antigos abrem como antes.
- Crypter: as palavras-passe e as chaves são apagadas da memória de forma muito mais completa (SHA-2/HMAC/PBKDF2 próprios com buffers apagáveis, sem mais cópias da palavra-passe deixadas pelos campos de palavra-passe).
- Gerador de palavras-passe: sugere 20 carateres; só os modos Legacy estão limitados a 16.

### Fixed
- Crypter: "Zip of encrypted files" agora mantém as pastas vazias.
- Crypter: um arquivo de pasta danificado (.dir.scpt) mostra o erro real e nunca deixa ficheiros para trás.
- Crypter: numa instalação nova (ainda sem a pasta do dicionário de key images) era escrito um erro no log a cada segundo.
