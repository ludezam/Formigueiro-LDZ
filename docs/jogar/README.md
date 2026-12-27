# Formigueiro LDZ para navegador

Versão estática jogável em computador, celular e navegador de TV. O progresso
fica no armazenamento local do navegador. O jogo inclui símbolos acessíveis,
animação das rotas, áudio opcional, recorde e marcos a cada dez mosaicos.

## Abrir localmente

Com Node.js 18 ou superior, execute na raiz do projeto

~~~sh
node docs/jogar/serve.mjs
~~~

Abra [http://127.0.0.1:4173](http://127.0.0.1:4173). Não há dependências para
instalar. Para testar o motor

~~~sh
node --test docs/jogar/tests/*.test.mjs
~~~

## Instalar como aplicativo

No navegador compatível, use **Instalar jogo** quando o botão aparecer.
No iPhone ou iPad, abra o menu Compartilhar do Safari e escolha
 **Adicionar à Tela de Início**. Após o primeiro acesso com internet,
o navegador armazena os arquivos para jogar offline. A instalação depende
do suporte do navegador e de HTTPS ou localhost.

Ao alterar arquivos publicados, incremente a versão do cache em `sw.js`
e atualize a lista de arquivos e as versões das URLs com parâmetros em
`index.html` e `sw.js` quando necessário.

## Hospedagem

Publique o conteúdo da pasta `docs/jogar` em uma hospedagem estática que sirva
arquivos JavaScript com o tipo MIME correto. A entrada é `index.html`. Os
arquivos usam caminhos relativos e funcionam também em uma subpasta. O servidor
`serve.mjs` é destinado a testes locais.

O navegador exige uma interação antes de reproduzir áudio. Ative a música no
botão do cabeçalho. Os efeitos podem ser desligados separadamente. Teclas 1, 2
e 3 escolhem os grupos da primeira linha. Também é possível usar Tab, setas e
Enter.

O progresso pertence ao navegador e ao endereço onde foi criado. Limpar os
dados do site pode apagar a partida e os marcos. Não há sincronização entre
aparelhos.
