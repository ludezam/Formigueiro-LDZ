# Formigueiro LDZ

Protótipo de um quebra-cabeça Android nativo para celular e Android TV. As
regras acordadas e o plano visual estão em [docs/PROJETO.md](docs/PROJETO.md).

## Compilar

O primeiro APK a gerar é o da Android TV. Neste ambiente, o script usa as
ferramentas Android compartilhadas e salva o resultado em `dist/`:

```powershell
.\scripts\build-apk.ps1 -Target tv
```

Quando a versão da TV estiver pronta, o celular pode ser gerado em outra
execução:

```powershell
.\scripts\build-apk.ps1 -Target celular
```

Em outro computador, use o Gradle Wrapper: `gradlew.bat :app:assembleTvDebug`.

## Distribuição

Os APKs de depuração são assinados para instalação por sideload. O workflow de
GitHub Actions compila e publica o APK da TV em um lançamento quando uma tag
`v*` é enviada.

