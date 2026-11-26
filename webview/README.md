# WebRTC Stats Dashboard

Dashboard 100% front-end para análise de arquivos JSON de estatísticas WebRTC.

## Como usar

1. Extraia o arquivo ZIP.
2. Abra `index.html` em um navegador moderno.
3. Clique em **Selecionar arquivo JSON**.
4. Escolha um JSON contendo um array de registros WebRTC.

Também são aceitos objetos com o array dentro de `data` ou `stats`.

## Estrutura esperada

Cada registro deve utilizar `timestampMs` como referência temporal e pode conter:

- `latencyMs`
- `jitterAudioMs`
- `jitterVideoMs`
- `packetsLost`
- `packetsReceived`
- `packetsSent`
- `bitrateAudioKbps`
- `bitrateVideoKbps`
- `videoWidth`
- `videoHeight`
- `videoFps`

Os campos `connectionState`, `elapsedMs` e `packetLossPercent` não são necessários. Campos adicionais são ignorados.

Exemplo mínimo:

```json
[
  {
    "timestampMs": 1784814389827,
    "latencyMs": 4,
    "jitterAudioMs": 10,
    "jitterVideoMs": 10,
    "packetsLost": 0,
    "packetsReceived": 0,
    "packetsSent": 0,
    "bitrateAudioKbps": null,
    "bitrateVideoKbps": null
  }
]
```

## Cálculos

### Tempo decorrido

O eixo temporal é calculado com:

```text
timestampMs da amostra - timestampMs da primeira amostra
```

### Perda de pacotes na recepção

O JavaScript calcula a perda acumulada em cada ponto do gráfico e o percentual final do período com:

```text
packetsLost / (packetsReceived + packetsLost) * 100
```

O denominador representa o total de pacotes esperados na recepção: os que chegaram mais os que foram considerados perdidos.

`packetsSent` não é usado nessa conta porque representa o fluxo de saída. Misturar `packetsLost` da recepção com `packetsSent` da transmissão combina direções diferentes. Para medir perda do que foi enviado, é necessário usar estatísticas reportadas pelo receptor remoto para o mesmo fluxo de saída, como `remote-inbound-rtp`/`fractionLost`.

Quando `packetsReceived + packetsLost` é zero, a porcentagem é considerada `0%`.

### Totais de pacotes

Como `packetsLost`, `packetsReceived` e `packetsSent` são contadores cumulativos que começam em zero, o total exibido corresponde ao último valor válido de cada contador.

### Resumo

O painel mostra médias apenas para:

- latência;
- jitter de áudio;
- jitter de vídeo;
- bitrate de áudio;
- bitrate de vídeo.

Também mostra:

- percentual de perda de pacotes no período, calculado com os totais finais;
- total de pacotes perdidos;
- total de pacotes recebidos;
- total de pacotes enviados.

Não é exibida média de `packetsLost`, pois esse campo é um contador cumulativo.

Valores nulos ou inválidos são ignorados nas médias.

## Dependências

Nenhuma. O gráfico é desenhado com a API Canvas nativa e o arquivo é processado somente no navegador.
