# VOX Android — v0.1.0 (protótipo)

Android 8+. Offline, sem gravação em disco. Selecione o microfone externo, toque em Testar microfone (sem reproduzir), conceda permissão e observe a rota real e o nível de sinal. Compare falando próximo ao microfone do fone e longe do celular. Se a entrada não estiver exposta pelo Android, o aplicativo não pode criar uma entrada física.

Para transmissão, selecione explicitamente a saída (caixa Bluetooth, por exemplo). Comece com volume baixo, mantenha distância da caixa e pare imediatamente se houver microfonia. O app interrompe a transmissão ao sair da tela ou quando muda um dispositivo. Efeitos: Natural, Rádio, Entidade (modulação), Espectral (eco). Atraso intencional 0–5000 ms. Não inclui pitch/formantes reais, cancelamento de eco, filtro antimicrofonia nem segundo plano. Rotas Bluetooth dependem do Android e podem não funcionar. Latência real depende do aparelho.

## APK
Veja Actions > Compilar VOX APK > Artifacts > VOX-APK, ou Releases, depois de uma compilação bem-sucedida. APK de teste com assinatura debug, não uma release de produção. Builds diferentes podem ter chaves debug diferentes; nesse caso desinstale a versão antiga antes de instalar.

## Compilação local
JDK 17, Android SDK 35, Gradle 8.9: `gradle :app:assembleDebug`. Resultado: `app/build/outputs/apk/debug/app-debug.apk`. Teste DSP sintético incluído; teste físico no celular ainda necessário.
