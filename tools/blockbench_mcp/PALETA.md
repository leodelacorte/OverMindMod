# Bíblia de Arte ModTek — Paleta & Coesão Visual

Objetivo: garantir que **qualquer print** de Era 1, Era 2 ou Era 3 seja reconhecida na hora como **ModTek**.

## 1. Base Estrutural Unificada (todas as eras)
| Material | Sombra | Base | Realce | Uso |
|---|---|---|---|---|
| **Aço Escuro (recesso/borda)** | `#14181F` | `#1B1F27` | `#2B3240` | Sombras profundas, vãos, molduras de tela, cabos |
| **Grafite Escovado (chassi)** | `#2B303A` | `#3A4250` | `#4E596B` | Carcaças, bases, pés, pilares, estruturas |
| **Titânio Claro (carenagem)** | `#9AA7B8` | `#C8D1DC` | `#E6EDF5` | Painéis limpos, tampas, cantoneiras, laboratório |
| **Vidro Borossilicato** | `#4A6B7C` (α≈90) | `#8AC4D6` (α≈55) | `#D8F3FF` (α≈120) | Reflexo diagonal fino, moldura metálica grafite |

## 2. Acentos por Era (sempre sobre a base acima)
| Era | Cor Sombra | Cor Base | Cor Brilho | Onde usar |
|---|---|---|---|---|
| **Era 1 — Oficina Industrial** | `#6E4B18` | `#C99846` (Latão) | `#F0CF7A` | Rebites, mancais, válvulas, engrenagens, placas |
| **Era 1 — Cobre Condutor** | `#5E2F1A` | `#B86A3B` (Cobre) | `#E89E68` | Bobinas, barramentos, tubulação quente |
| **Era 2 — Química / Eletroquímica** | `#145E54` | `#28B8A2` (Verde-água) | `#92F2E2` | Soluções, tanques, LEDs de processo |
| **Era 2 — Pressão / Térmico** | `#8A4512` | `#E88B28` (Âmbar) | `#FFD070` | Vórtice supercrítico, fornalha, piezo, alertas |
| **Era 3 — Data Center / IA** | `#0F5B73` | `#35D6F0` (Ciano) | `#B8F6FF` | Telas, fibra óptica, racks, terminal de IA |
| **Era 3 — Cimática / Eco / Fotônica** | `#4B2B85` | `#A87BFF` (Violeta) | `#DFC8FF` | Ressonância, eco temporal, prisma, escudos |
| **Alerta / Perigo** | `#6E1612` | `#FF4433` | `#FF9E8A` | `OVERHEATED`, Quench, falhas |

## 3. Regras de Ouro (proibido quebrar)
1. **Regra de Pixel-Art:** contorno sempre em **sombra tingida** (nunca `#000000` puro). Realce sempre no topo-esquerda (`-1, -1`).
2. **Hue-Shifting obrigatório:** sombras puxam para **azul/roxo frio**; brilhos puxam para **amarelo/ciano claro**.
3. **Sem ruído aleatório barato:** textura de metal usa **faixas escovadas + rebites nos cantos + sombra assada na borda**.
4. **Silhueta primeiro:** todo modelo 3D precisa ser reconhecível mesmo pintado todo de preto.
5. **Densidade de *texel*:** blocos/itens padrão em `32×32`; atlas UV apenas quando houver geometria 3D complexa (`128×128` ou `256×256`).
6. **Zero textura vanilla:** tudo `modtek:*`.
