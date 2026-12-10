# VOX Android — v0.4.0 (protótipo)

Android 8+. Offline, sem gravação em disco. Selecione o microfone externo, toque em Testar microfone (sem reproduzir), conceda permissão e observe a rota real e o nível de sinal. Compare falando próximo ao microfone do fone e longe do celular. Se a entrada não estiver exposta pelo Android, o aplicativo não pode criar uma entrada física.

Para transmissão, selecione explicitamente a saída (caixa Bluetooth, por exemplo). Comece com volume baixo, mantenha distância da caixa e pare imediatamente se houver microfonia. O app interrompe a transmissão ao sair da tela ou quando muda um dispositivo. Efeitos: Natural (diagnóstico), Rádio amaldiçoado, Entidade, Espectral, Abissal, Possessão, Devorador, Oráculo profano, Sussurro do vazio, Corrompido, Morto inquieto, Colosso. Atraso intencional 0–5000 ms. Inclui transposição real de pitch por janelas sobrepostas; os formantes acompanham a transposição, com EQ de ressonância (não é controle independente de formantes). Não inclui segundo plano. Rotas Bluetooth dependem do Android e podem não funcionar. Latência real depende do aparelho.

## APK
Veja Actions > Compilar VOX APK > Artifacts > VOX-APK, ou Releases, depois de uma compilação bem-sucedida. APK de teste com assinatura debug, não uma release de produção. Builds diferentes podem ter chaves debug diferentes; nesse caso desinstale a versão antiga antes de instalar.

## Compilação local
JDK 17, Android SDK 35, Gradle 8.9: `gradle :app:assembleDebug`. Resultado: `app/build/outputs/apk/debug/app-debug.apk`. Teste DSP sintético incluído; teste físico no celular ainda necessário.

## Proteção de áudio (0.2)
Comece com Natural, atraso 0, volume de transmissão 10% e caixa em volume mínimo. Use microfone próximo da boca, caixa voltada para os ouvintes e longe do microfone. A proteção experimental analisa tons persistentes com FFT, aplica até três filtros notch, reduz ganho e interrompe a reprodução em caso de tom forte persistente ou saturação. Pode confundir assobios, notas sustentadas ou sons musicais com realimentação. Noise Gate ajustável; diminua o limiar se cortar palavras. Limitador nunca aumenta ganho. AEC e supressão de ruído nativos são opcionais e têm estado exibido, sem garantia de eficácia com saída Bluetooth A2DP; AGC é desativado quando possível. Nenhum algoritmo garante eliminar microfonia. Testes sintéticos não equivalem a testes acústicos no aparelho.
Referências: https://www.shure.com/en-US/insights/how-to-control-feedback-in-a-sound-system e https://developer.android.com/reference/android/media/audiofx/AcousticEchoCanceler

## Vozes 0.3
Entidade é a voz padrão: três camadas transpostas (-5,5, -10 e -2,7 semitons), sem mistura direta do sinal original; saturação suave, equalização e reflexos discretos. Todos os efeitos macabros usam transposição, não só eco. Natural permanece apenas para diagnóstico. Algoritmo granular com três janelas Hann sobrepostas e memória limitada; pode introduzir textura granular e latência adicional variável de cerca de 5–90 ms, além dos buffers e Bluetooth. Sem IA, downloads ou amostras externas. A qualidade subjetiva precisa ser testada no aparelho. Proteção antimicrofonia da versão 0.2 preservada.
Referências técnicas: https://cycfi.github.io/q/q/v1.6/reference/pitch_shifting.html e https://faustlibraries.grame.fr/libs/misceffects/ ; inspiração de design vocal: https://blogs.napier.ac.uk/sounddesign/2026/09/07/creature-sound-design/

## Latência e ganho 0.4
Rápido (padrão): blocos de 240 amostras (5 ms a 48 kHz), buffer de captura mínimo compatível, solicita AudioTrack low latency, reduz buffer de saída e aumenta se houver underruns. Janela granular 45 ms + 2 ms mínimos, contra 85 ms + 5 ms em Qualidade. A janela não é uma medição de latência total. O modo rápido pode alterar a textura da voz; Qualidade preserva a janela anterior. 0 ms remove imediatamente o atraso intencional, não o atraso físico. Ajuste de 1 ms e atalhos. Gain 0–200%, limitado e suavizado; acima de 100% aumenta risco de microfonia. A proteção anterior segue ativa por padrão. Diagnóstico exibe buffers e underruns, não a latência acústica total. Bluetooth pode ignorar o modo rápido e manter latência alta; cabo AUX ou USB é preferível. Referência: https://developer.android.com/reference/android/media/AudioTrack#PERFORMANCE_MODE_LOW_LATENCY .
