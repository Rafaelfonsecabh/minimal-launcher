# Minimal

Launcher para Android o mais simples possível: sem ícones e sem gaveta de apps. Na tela aparecem só a hora, a data e os nomes dos apps que você escolheu.

## Como funciona

- Na primeira instalação aparecem 6 espaços escritos "config". Tocando num deles, você escolhe o app que fica ali, e o nome dele aparece no lugar.
- Tocar num nome abre o app. Segurar um nome troca o app ou devolve o espaço para "config".
- Tocar na hora abre os alarmes. Tocar na data abre o calendário.
- Deslizar para a direita abre o telefone. Deslizar para a esquerda abre a câmera.
- Um pontinho ao lado do nome indica que o app tem notificação. Para isso, é preciso dar acesso às notificações nos ajustes.
- A engrenagem no canto inferior direito abre os ajustes:
  - **Papel de parede:** Preto, Natureza, Tecnologia, Espaço e Oceano, desenhados em código, sem imagens. Também dá para adicionar fotos suas pelo botão +. Segure uma foto para removê-la.
  - **Tela inicial:** quantos apps aparecem (de 1 a 20; acima de 10, em duas colunas), tamanho da hora e dos nomes, alinhamento à esquerda ou no centro, pontinho de notificação e tela inicial padrão.

Funciona do Android 8 (API 26) em diante. Não usa nenhuma biblioteca além do próprio Android.

## Compilar

Abra a pasta no Android Studio e use *Build → Build APK(s)*, ou pela linha de comando:

```sh
./gradlew assembleRelease
```

O APK sai em `app/build/outputs/apk/release/app-release.apk`. Ele vem assinado com a chave de debug, para facilitar a instalação manual. Para publicar na Play Store, configure uma chave própria em `app/build.gradle.kts`.

## Código

| Arquivo | O que faz |
| --- | --- |
| `MainActivity.kt` | Tela inicial: hora, data, espaços de atalho e gestos |
| `PickerActivity.kt` | Lista de apps para escolher o app de um espaço |
| `SettingsActivity.kt` | Ajustes |
| `Wallpaper.kt` | Desenho dos papéis de parede |
| `CustomWallpapers.kt` | Fotos do usuário usadas como papel de parede |
| `NotificationDots.kt` | Serviço que observa quais apps têm notificação |
| `Apps.kt` / `Prefs.kt` | Lista de apps instalados e preferências salvas |
