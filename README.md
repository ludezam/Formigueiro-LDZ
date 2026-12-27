# Formigueiro LDZ

Protótipo de um quebra-cabeça Android nativo para celular e Android TV. As
regras acordadas e o plano visual estão em [docs/PROJETO.md](docs/PROJETO.md).

## Compilar

O script usa as ferramentas Android compartilhadas e salva os APKs em `dist/`.
Para gerar a versão da Android TV, execute

```powershell
.\scripts\build-apk.ps1 -Target tv
```

Para gerar a versão do celular, execute

```powershell
.\scripts\build-apk.ps1 -Target celular
```

Em outro computador, use o Gradle Wrapper com `:app:assembleTvDebug` e
`:app:assemblePhoneDebug`.

## Jogo no navegador

Jogue em [Formigueiro LDZ no navegador](https://ludezam.github.io/Formigueiro-LDZ/jogar/). O código web está em [docs/jogar](docs/jogar/).

## Distribuição

Os APKs de depuração são assinados para instalação direta. Os dois arquivos
estão disponíveis nos [lançamentos](https://github.com/ludezam/Formigueiro-LDZ/releases).
A [página de download](https://ludezam.github.io/Formigueiro-LDZ/) identifica
dispositivos compatíveis e oferece escolha manual quando necessário.
O GitHub Actions compila as duas versões e disponibiliza os arquivos como artefatos.
A assinatura de uma compilação local pode diferir da assinatura do Actions.
