# InBaixador

App Android simples para baixar **vídeo**, **áudio** ou **GIF** de posts do X e de vídeos do YouTube,
salvando direto na galeria. Feito para S24 Ultra / S25 Ultra (arm64, Android 14+), funciona em qualquer
Android 10+ arm64.

## Como instalar no celular

1. Abra a página **Releases** deste repositório no navegador do celular (logado no GitHub, se o repositório for privado).
2. Na versão mais nova, toque em `InBaixador-vN.apk`.
3. Abra o arquivo baixado. Na primeira vez o Android pede para permitir "instalar apps desconhecidos"
   para o navegador: permita e volte.
4. Versões novas instalam por cima da antiga (mesma chave de assinatura).

O APK é gerado sozinho pelo GitHub Actions a cada mudança na branch `main`
(aba **Actions** → *Gerar APK*). Também dá para rodar manualmente em *Run workflow*.

## Como usar

1. Copie o link do post/vídeo (no app do X ou do YouTube: Compartilhar → Copiar link).
2. No InBaixador, toque em **Colar**: ele já busca as informações.
3. Escolha:
   - **Vídeo**: qualidade (4K, 1080p, 720p…). Salva em *Filmes/InBaixador*, aparece na Galeria.
   - **Áudio**: MP3 ou M4A. Salva em *Música/InBaixador*.
   - **GIF**: início, duração (até 30 s), largura e fps. Salva em *Imagens/InBaixador*, aparece na Galeria.
4. Toque em **Baixar**.

Se o YouTube parar de funcionar, toque em **Atualizar motor** (o app também se atualiza sozinho uma vez por dia).

## Como funciona

- Interface em Kotlin + Jetpack Compose.
- Downloads com [yt-dlp](https://github.com/yt-dlp/yt-dlp) rodando no celular via
  [youtubedl-android](https://github.com/JunkFood02/youtubedl-android) (traz Python, ffmpeg e QuickJS).
- Vídeo: prefere H.264 + AAC em MP4, para tocar em qualquer lugar.
- GIF: o yt-dlp baixa só o trecho escolhido e o ffmpeg converte com paleta otimizada.
- Arquivos vão para a galeria pelo MediaStore (não precisa de permissão de armazenamento).

## Observações

- Uso pessoal. Baixar do YouTube vai contra os termos de serviço dele; respeite direitos autorais.
- O download roda com o app aberto (a tela fica acesa durante o download).
- `app/baixador.keystore` é uma chave de assinatura só para este app pessoal, guardada no repositório para
  que cada APK novo instale por cima do anterior. Não use para mais nada.
