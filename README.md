# Minimal

Launcher para Android o mais simples possível: sem ícones e sem gaveta de apps. Na tela aparecem só a hora, a data e os nomes dos apps que você escolheu.

## Como funciona

- Na primeira instalação aparecem 6 espaços escritos "config". Tocando num deles, você escolhe o app que fica ali, e o nome dele aparece no lugar.
- Tocar num nome abre o app.
- Segurar um nome e arrastar para outro espaço troca os dois de lugar. Segurar e soltar sem mover abre as opções: trocar o app, renomear (o nome que aparece na tela) ou tirar.
- Tocar na hora abre os alarmes. Tocar na data abre o calendário.
- Deslizar para a direita abre o telefone, para a esquerda abre a câmera e para baixo abre a busca: digite parte do nome e toque em "Ir" para abrir o primeiro resultado.
- Embaixo da data podem aparecer a bateria, o próximo alarme e o próximo compromisso da agenda (cada um liga e desliga nos ajustes).
- Um pontinho ao lado do nome indica que o app tem notificação. Para isso, é preciso dar acesso às notificações nos ajustes.
- A engrenagem no canto inferior direito abre os ajustes:
  - **Papel de parede:** Preto, Natureza, Tecnologia, Espaço e Oceano, desenhados em código, sem imagens. Também dá para adicionar fotos suas pelo botão +. Segure uma foto para removê-la.
  - **Tela inicial:** quantos apps aparecem (de 1 a 20; acima de 10, em duas colunas), tamanho da hora e dos nomes, alinhamento à esquerda ou no centro, bateria/alarme/compromisso embaixo da data, esconder a barra de status, vibração ao tocar, pontinho de notificação e tela inicial padrão.

Funciona do Android 8 (API 26) em diante. Não usa nenhuma biblioteca além do próprio Android.

## Compilar

Abra a pasta no Android Studio e use *Build → Build APK(s)*, ou pela linha de comando:

```sh
./gradlew assembleRelease
```

O APK sai em `app/build/outputs/apk/release/app-release.apk`.

### Assinatura

O Android só instala uma atualização por cima se ela for assinada com a mesma chave da versão instalada. O build lê a chave das variáveis de ambiente `MINIMAL_KEYSTORE` (caminho do arquivo), `MINIMAL_KEYSTORE_PASSWORD`, `MINIMAL_KEY_ALIAS` e `MINIMAL_KEY_PASSWORD`. Sem elas, usa a chave de debug da máquina, que muda de um computador para outro.

### Compilação automática

O GitHub Actions (`.github/workflows/build.yml`) compila e roda o lint a cada mudança na `main`. Com o segredo `KEYSTORE_BASE64` configurado no repositório (o arquivo da chave em base64), ele também guarda o APK de cada build e, ao enviar uma tag `v*`, publica uma Release com o APK. Sem o segredo, ele só compila e verifica.

## Baixar

As versões prontas para instalar ficam em [Releases](../../releases).

## Código

| Arquivo | O que faz |
| --- | --- |
| `MainActivity.kt` | Tela inicial: hora, data, espaços de atalho e gestos |
| `PickerActivity.kt` | Lista de apps para escolher o app de um espaço |
| `SettingsActivity.kt` | Ajustes |
| `Wallpaper.kt` | Desenho dos papéis de parede |
| `CustomWallpapers.kt` | Fotos do usuário usadas como papel de parede |
| `NotificationDots.kt` | Serviço que observa quais apps têm notificação |
| `SearchActivity.kt` | Busca rápida de apps |
| `HomeInfo.kt` | Bateria, próximo alarme e próximo compromisso |
| `Window.kt` | Tela de ponta a ponta e barra de status |
| `Apps.kt` / `Prefs.kt` | Lista de apps instalados e preferências salvas |
