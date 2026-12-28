# WristBreeze

[English](README.md) · **Português**

Controle seu ar-condicionado split TCL pelo relógio com Wear OS. O fundo é preto e as cores são baixas, para usar à noite sem clarear o quarto.

> **Projeto não oficial.** O WristBreeze não tem ligação com a TCL nem suporte dela. Ele usa o mesmo serviço do app TCL Home, que a TCL não documenta e pode mudar a qualquer momento.

![Telas do WristBreeze: principal, altura do vento, lado do vento, modo, mais e brilho](docs/screens-pt.png)

## O que foi testado

Os testes foram feitos em um único conjunto:

- **Ar-condicionado:** TCL T-Pro 2.0 **TAC-12CHTG2-INV** (split, 12.000 BTU, inverter, quente e frio, 220 V)
- **Relógio:** OPPO Watch X (Wear OS, Android 14)

| Função | Situação no ar de verdade |
|---|---|
| **Ajuste vertical do vento (posições e oscilação)** | ✅ Testado e funcionando |
| **Ajuste horizontal do vento (posições e oscilação)** | ✅ Testado e funcionando |
| **Aumentar e diminuir a temperatura** | ✅ Testado e funcionando |
| Ligar e desligar | ✅ Testado e funcionando |
| Modo (frio, quente, desumidificar, ventilar, automático) | ⚠️ Deve funcionar, sem confirmação |
| Velocidade do vento | ⚠️ Deve funcionar, sem confirmação |
| Vento suave, Eco, Repouso, Saúde, Secagem interna | ⚠️ Deve funcionar, sem confirmação |

As funções com ⚠️ enviam os comandos esperados a um ar simulado, mas ninguém conferiu como um aparelho de verdade reage. **Leve isso em conta antes de instalar.** Se você testar, [conte como foi](../../issues/new/choose).

### Vai funcionar com o meu ar?

| Seu ar | Expectativa |
|---|---|
| Split TCL que você já controla pelo app TCL Home | Deve funcionar. As funções do ar só aparecem se o aparelho informar que as tem. |
| TCL portátil ou de janela | Incerto. O modo e a velocidade ficam escondidos, porque a numeração pode ser diferente nesses aparelhos. |
| Sem Wi-Fi ou fora do TCL Home | Não funciona. |

## O que é preciso

- Relógio com Wear OS 3 ou mais novo. Apple Watch e relógios com Tizen não servem.
- Internet no relógio, por Wi-Fi ou pelo celular pareado.
- Conta TCL **com e-mail e senha**.
- Um computador, só para a instalação.

### Qual conta TCL usar

**A sua conta de sempre funciona.** Se você entra no TCL Home com e-mail e senha, pode usar os mesmos dados no relógio. A segunda conta é opcional.

**A TCL pode bloquear a conta?** É possível, porque este app não é oficial. Não conhecemos nenhum caso, mas não dá para descartar. Se acontecesse com a sua conta principal, você poderia perder também o acesso ao ar pelo TCL Home.

Para evitar esse risco, use uma segunda conta só para o relógio. Ela também é necessária se você entra no TCL Home sem senha, por exemplo com o Google.

1. Crie uma segunda conta no TCL Home, na mesma região, com uma senha que você não use em outro lugar.
2. Na conta principal, compartilhe o ar com ela.
3. Entre com a segunda conta no celular, aceite o convite e veja se ela controla o ar.

## Instalar

1. Baixe o `WristBreeze.apk` na [versão mais recente](../../releases/latest).
2. Baixe no computador o [Android SDK Platform-Tools](https://developer.android.com/tools/releases/platform-tools) e descompacte. É nele que vem o `adb`.
3. No relógio, abra **Configurações > Sobre o relógio** e toque 7 vezes no número da versão.
4. Em **Opções do desenvolvedor**, ligue a **Depuração ADB** e a **Depuração por Wi-Fi**. O relógio e o computador precisam estar na mesma rede Wi-Fi. Os nomes dos menus variam conforme o relógio.
5. Em **Depuração por Wi-Fi**, toque em **Parear novo dispositivo**. Abra um terminal na pasta do Platform-Tools, rode o comando abaixo com o endereço dessa tela e digite o código de pareamento:

   ```
   adb pair IP:PORTA
   ```

6. Volte uma tela no relógio. Ela mostra outro endereço, com uma porta diferente. Use esse aqui:

   ```
   adb connect IP:PORTA
   adb -s IP:PORTA install -r caminho/para/WristBreeze.apk
   ```

7. Abra o **WristBreeze** no relógio e entre com a sua conta TCL.
8. Desligue a depuração por Wi-Fi e a depuração ADB. Elas gastam bateria e deixam uma porta de acesso aberta na sua rede.

No PowerShell do Windows, no macOS e no Linux, digite `./adb` no lugar de `adb` se o comando não for encontrado.

**Para atualizar**, instale a versão nova do mesmo jeito. O login continua salvo.
**Para desinstalar**, remova pelo relógio, como qualquer outro app.

## Como usar

- O botão do topo abre os modos. As setas abrem a altura e o lado do vento.
- **•••** abre a velocidade do vento, as outras funções, o brilho do app, o idioma e a saída da conta.
- O **brilho do app** vai das cores para a noite (0%) às cores para o dia (100%). Ele muda só o app, não o relógio.
- Trocar de modo desliga o Eco e o Turbo e redefine a velocidade do vento.
- **"O ar não confirmou"** quer dizer que o comando foi enviado, mas o ar não informou a mudança. Ele pode estar fora da rede, ou a função pode não existir no modo atual.

## Privacidade

- O app fala só com os servidores da TCL e com os da Amazon Web Services que a TCL usa. Não tem anúncios, estatísticas de uso nem servidor próprio.
- A sessão fica no relógio, cifrada com uma chave guardada pelo Android Keystore. O app guarda um resumo da senha (MD5, o formato que a TCL exige), não a senha em si. O MD5 é fraco, mais um motivo para usar uma senha exclusiva.

## Riscos conhecidos

- A TCL pode mudar o serviço, e o app pode parar de funcionar sem aviso.
- A TCL pode bloquear contas que usam apps não oficiais. Veja [qual conta usar](#qual-conta-tcl-usar).
- O programa não tem garantia. Veja a [licença](LICENSE).

## Compilar

É preciso ter o JDK 17 e o Android SDK (plataforma 36).

```
./gradlew testDebugUnitTest assembleRelease
```

O APK sai em `app/build/outputs/apk/release`. Sem uma chave própria, ele é assinado com a sua chave de depuração e não atualiza uma cópia instalada pela página de versões.

Para experimentar sem um ar, rode `python teste/simulador.py` e instale a versão debug num emulador de Wear OS. Ela só conversa com o simulador, e o login de teste está no próprio arquivo.

Veja em [CONTRIBUTING.md](CONTRIBUTING.md) como informar um modelo, acrescentar um idioma ou enviar código.

## Créditos

A comunicação com a TCL segue o projeto [ha-tcl-home-unofficial-integration](https://github.com/nemesa/ha-tcl-home-unofficial-integration), de András Nemes (MIT). Sem esse trabalho, este app não existiria. Veja [THIRD-PARTY-NOTICES.md](THIRD-PARTY-NOTICES.md).

Distribuído sob a [licença MIT](LICENSE). TCL e os outros nomes são marcas de seus donos e aparecem aqui só para dizer com o que o app funciona.
