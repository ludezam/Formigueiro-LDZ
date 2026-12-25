# Formigueiro LDZ

## Conceito

Quebra-cabeça solo, contínuo e offline. O jogador limpa mosaicos coloridos ao
escolher grupos de formigas, planejar a ordem das cores e manter livres cinco
espaços de espera.

## Regras combinadas

- Cada mosaico é uma figura reconhecível, como fruta, casa, inseto ou animal.
- O jogo escolhe figuras e gera variações automaticamente. A sequência fica
  mais difícil em ritmo variável, até um patamar alto e finito de oito cores.
- Cada figura do catálogo aparece uma vez por ciclo. A ordem é embaralhada e
  a última figura não se repete na virada do ciclo.
- Cada cor tem um símbolo fixo além da cor; o símbolo aparece no mosaico e no
  grupo de formigas correspondente.
- Há cinco espaços de espera e até nove grupos visíveis numa grade 3×3.
- Tocar ou confirmar um grupo o move para um espaço livre. A grade repõe a
  escolha com o próximo grupo da fila finita do mosaico.
- Cada formiga leva um bloco da própria cor. Ela só sai quando encontra um
  bloco correspondente exposto em uma das quatro laterais do mosaico.
- As formigas percorrem o contorno externo e não atravessam blocos.
- Os grupos pretos são distribuídos entre os coloridos. Ambos podem trabalhar
  ao mesmo tempo, enquanto houver peças acessíveis. O contorno preto bloqueia
  a passagem até que suas formigas retirem o trecho correspondente.
- A geração acrescenta peças isoladas e varia o tamanho dos grupos para
  aumentar a dificuldade. A sequência gerada mantém uma ordem possível de vitória.
- Com os cinco espaços ocupados, as formigas trabalham com o dobro da
  velocidade. A velocidade normal volta quando um espaço libera, exceto
  quando não há mais grupos para escolher. Nesse caso, 2× continua até o fim.
- Um espaço de espera só libera quando todas as formigas daquele grupo saem.
- Os grupos e o mosaico são gerados para sempre haver uma sequência vencedora.
  Escolhas que ocupem os cinco espaços sem uma cor acessível podem travar a
  partida.
- Ao limpar o mosaico, começa outro automaticamente. O recorde local conta
  mosaicos limpos na maior sequência. A partida atual também pode ser retomada.
- A cada 10 mosaicos concluídos, o jogo grava um marco. Após travar, o jogador
  pode voltar ao último marco e continuar a sequência dali.

## Áudio e momentos de jogo

- Música de fundo “Madeira suave”, baixa e com controle separado dos efeitos.
- Efeitos previstos: passos “pic pic pic”, bloco retirado, grupo esvaziado,
  vitória e derrota.
- Ao limpar um mosaico, confetes e formigas festejam com um som de vitória.
- Ao travar, a tela mostra a sequência e o recorde, além do texto:
  “Poxa, ficamos com fome por sua causa...” e um som triste.
- Não há tutorial inicial.

## Plataforma e atualizações

- Projeto Android nativo, com dois APKs: celular em modo retrato e Android TV
  em modo paisagem, navegação por controle e D-pad.
- Partida, recorde, preferências e conteúdo base ficam no aparelho e funcionam
  sem internet.
- O jogo pode consultar lançamentos públicos do GitHub para encontrar novos
  pacotes de figuras. Ele pede confirmação antes de baixar, usa Wi-Fi quando
  disponível e permite dados móveis.
- Os APKs ficam disponíveis no repositório público `ludezam/Formigueiro-LDZ`.
- Ao abrir, o jogo consulta o lançamento mais recente e oferece a atualização
  do APK correspondente ao aparelho. O usuário confirma o download e a
  instalação no Android. Sem internet, a partida continua disponível.
- O APK baixado é conferido pelo hash, identificador, versão e assinatura
  antes de ser entregue ao instalador do Android.

## Direção visual

- Paleta inspirada na referência: areia clara, ciano, rosa intenso, verde-lima
  e contorno azul-petróleo. A cor nunca é o único sinal de identificação.
- Mosaico de blocos como elemento principal. Formigas ilustradas percorrem a
  borda; animação aparece em resposta a jogadas, sem movimento contínuo inútil.
- Celular: composição vertical com mosaico, cinco esperas e grade 3×3.
- TV: composição ampla, mosaico à esquerda e controles de jogo à direita.
- Texto em português do Brasil, com tipografia arredondada e foco visível na TV.

## Primeira entrega

A primeira entrega é um protótipo instalável com partida contínua, controle por
toque e D-pad, salvamento local, dois APKs e fluxo inicial para pacotes de
figuras via GitHub. Arte final, biblioteca extensa de figuras e balanceamento
da geração podem evoluir depois sem mudar as regras centrais.
