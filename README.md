# Honor - Spam Block

Aplicativo Android para filtrar chamadas indesejadas usando o serviço de triagem de chamadas do sistema (`CallScreeningService`). Requer Android 10 (API 29) ou superior.

## O que faz

- Permite adicionar e remover números de uma lista local de bloqueio.
- Bloqueia chamadas que a operadora identifica como números inválidos.
- Opcionalmente bloqueia números que não estão nos contatos. A primeira chamada é bloqueada; chamadas do mesmo número que cheguem novamente em menos de 2 minutos são permitidas.
- Mantém visíveis as chamadas bloqueadas no registro e nas notificações do sistema.

## Ativação e permissões

1. Abra o app e toque em **Permitir filtro de chamadas**. Aceite que o Honor - Spam Block seja o app de identificação e triagem de chamadas.
2. Para bloquear números fora dos contatos, ative essa opção e conceda a permissão de acesso aos contatos.
3. Adicione números que você deseja bloquear na lista **Números bloqueados**.

Sem o papel de triagem concedido pelo Android, o serviço não pode filtrar chamadas. O acesso aos contatos é usado apenas para distinguir números salvos dos desconhecidos.

## Limitações

O app não consulta uma base externa de denúncias de spam. A identificação de spam usa a lista adicionada pelo usuário e o sinal de verificação da operadora. Se uma chamada vier com o número oculto, o Android não fornece um identificador que permita reconhecer uma segunda chamada como sendo do mesmo número.

## Compilar

Na raiz do projeto, execute:

```bash
./gradlew :app:assembleDebug
```

O APK de depuração será gerado em `app/build/outputs/apk/debug/app-debug.apk`.
