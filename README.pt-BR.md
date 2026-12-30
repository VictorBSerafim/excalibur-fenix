# Excalibur Fenix

[![Switch to English](https://img.shields.io/badge/English-30363d?style=for-the-badge)](README.md)
[![Português](https://img.shields.io/badge/Portugu%C3%AAs-1f6feb?style=for-the-badge)](README.pt-BR.md)

Um plugin para Paper 1.21.4 com um único santuário no mundo e uma espada cravada na pedra. Quem ajudou a derrotar o dragão do End pode tirar uma Excalibur, uma única vez. A espada continua na pedra para o próximo jogador. Quem derrotar o Wither com a Excalibur pode voltar à pedra e despertá-la.

![O santuário](docs/shrine.png)

A ideia vem do data pack Excalibur Remastered. Este plugin foi escrito do zero e não contém código, estruturas nem texturas dele. As duas espadas são modelos 3D originais. As imagens desta página são desenhos feitos a partir da planta e dos modelos do plugin, não capturas do jogo.

## Tirar a espada

![A espada na pedra](docs/sword-in-stone.png)

- Todo mundo que feriu um dragão que morreu pode tirar, não só quem deu o último golpe. O avanço que o próprio jogo dá por matar o dragão também vale, para dragões mortos antes de o plugin ser instalado.
- Clique na espada e fique perto por 3 segundos. Se você se afastar, sair do jogo ou encher o inventário, nada se perde: clique de novo.
- Um jogador por vez, uma espada por jogador.

## Despertar a espada

1. Derrote um Wither usando a sua própria Excalibur. Um golpe dela já conta, e todos os que fizerem isso na mesma luta ganham o direito, não só quem der o último golpe.
2. Volte ao santuário com ela na mão e uma estrela do Nether no inventário, e clique na pedra.
3. Fique perto, com a espada na mão, por 5 segundos. A estrela só é gasta no fim.

É a mesma espada: os encantamentos, o desgaste e o nome dado na bigorna continuam.

## A espada

![A Excalibur, à esquerda, e a Excalibur Desperta](docs/swords.gif)

| | Excalibur | Excalibur Desperta |
|---|---|---|
| Dano | 9 | 10 |
| Contra mortos-vivos, em um golpe carregado | +4 | +5 |
| Golpe giratório (botão direito) | 6 de dano nos monstros a até 3,5 blocos | 8 de dano nos monstros a até 4,5 blocos |
| Espera do giro | 8 segundos | 7 segundos |

As duas têm a espera normal de uma espada entre golpes (1,6 por segundo) e 2600 de durabilidade. Elas não quebram: no último ponto ficam fracas até serem consertadas, com barra de netherite na bigorna ou Remendo. Aceitam todos os encantamentos de espada, menos a Maldição do Desaparecimento. A luz da lâmina se apaga depois do giro e volta conforme ele recarrega.

- **O giro só machuca monstros.** Jogadores, aldeões, animais, bichos domados, golens, molduras e suportes de armadura ficam a salvo. Também ficam monstros na corda, em barco ou em carrinho, e aldeões zumbis sendo curados. Endermen, piglins e piglins zumbis só são atingidos se já estiverem atrás de alguém. O giro não atravessa paredes e não afeta o dragão.
- Com algo que não seja um totem na outra mão, agache para girar. Assim escudo, comida e tochas continuam funcionando.
- Só quem tirou a espada consegue pegá-la e usá-la. Outro jogador não a pega do chão nem a tira de um baú, mesmo do baú com os itens de quem morreu, como o do [Death Chest Fenix](https://github.com/VictorBSerafim/death-chest-fenix). Se ainda assim chegar a outras mãos, ela causa 1 de dano.
- Ela fica com o dono ou no baú do fim dele. Não entra em outros baús, funis, caixas de shulker, trouxas nem vasos, para que ninguém a leve embora dentro deles.
- O rebolo tira os encantamentos dela, para você encantar de novo. O resto da espada continua igual, e ela não pode ser juntada com outra.
- Ela não pode ser fundida, melhorada na mesa de ferraria, usada em receitas nem gasta para consertar outra espada.
- Largada no chão, ela não some, não queima e não explode, e monstros não a pegam. Se cair no vazio, volta para a pedra, e o dono pode tirá-la de novo. Quem já a despertou recebe outra desperta, mas sem os encantamentos.

## Construir o santuário

Na primeira vez que o servidor liga, o plugin procura a floresta de cerejeiras mais próxima do ponto de nascimento do mundo e constrói o santuário perto do meio dela. Se o mundo já começa em uma floresta de cerejeiras, ele usa a próxima. Florestas íngremes, pequenas demais ou com construções no caminho são puladas. O console mostra onde ficou, e `/excalibur info` também.

A busca calcula os biomas pela seed, fora da linha principal do servidor, e acontece uma vez só. Ela não muda um santuário que já existe, nem cria outro depois de `/excalibur desfazer`. Para escolher o lugar você mesmo, use `criar-sozinho: false` em `config.yml` antes da primeira vez, ou desfaça o santuário e construa outro.

### Escolher o lugar

Fique onde a espada deve aparecer, em um lugar razoavelmente plano, e use `/excalibur criar`. De longe ou pelo console, informe as coordenadas: `/excalibur criar <x> <z>`. Nada muda até você confirmar. O plugin mostra o contorno e avisa sobre blocos que a natureza não cria e sobre regiões do [vane](https://github.com/oddlama/vane); esses casos pedem uma confirmação separada. Ele se recusa a construir sobre baús, molduras e suportes de armadura, em terreno inclinado ou embaixo de uma árvore mais alta que o santuário.

O terreno é guardado antes, e `/excalibur desfazer` o devolve exatamente como era. Ninguém altera o santuário, nem administradores.

| Comando | O que faz |
|---|---|
| `/excalibur` | Diz se você já pode tirar ou despertar a espada |
| `/excalibur criar` | Administradores: confere o lugar onde você está e pede confirmação |
| `/excalibur criar <x> <z>` | O mesmo, no chão dessas coordenadas |
| `/excalibur desfazer` | Administradores: pede para retirar o santuário e devolver o terreno |
| `/excalibur confirmar`, `/excalibur cancelar` | Administradores: respondem ao pedido, em até 1 minuto |
| `/excalibur info` | Administradores: onde fica o santuário e quem tem espada |
| `/excalibur permitir <jogador>` | Administradores: conta o jogador como alguém que lutou contra o dragão |
| `/excalibur devolver <jogador>` | Administradores: deixa quem perdeu a espada tirar outra. A antiga perde o poder |

Administradores precisam da permissão `excaliburfenix.admin`, que os operadores já têm. Os textos dentro do jogo estão em português do Brasil.

## Instalação

1. Faça um backup do mundo.
2. Coloque o [`excalibur-fenix-1.2.0.jar`](dist/excalibur-fenix-1.2.0.jar) na pasta `plugins` do servidor.
3. Reinicie o servidor.

Os jogadores recebem a oferta de um pequeno pacote de texturas. Sem ele, as duas espadas parecem uma espada de ferro. Dano, bônus, alcance, esperas, durabilidade, encantamentos e a exigência do Wither podem ser mudados em `plugins/ExcaliburFenix/config.yml`.

**Antes de remover o plugin, desfaça o santuário.** Sem o plugin ele é feito de blocos comuns. As espadas mantêm o dano, mas perdem o bônus, o giro e as proteções.

## Compilar

Você precisa do JDK 21, da pasta `libraries` que o Paper 1.21.4 (build 232) cria ao ligar pela primeira vez, e de uma pasta com `vane-core` e `vane-regions` 1.17.3. No servidor, o vane é opcional.

```sh
./build.sh /caminho/jdk-21/bin /caminho/servidor/libraries /caminho/jars-do-vane
```

## Situação dos testes

Testado em um servidor Paper 1.21.4 separado, com jogadores simulados, junto com vane 1.17.3, Enderite Fenix 1.2.0, Death Chest Fenix 1.0.0, Survival Fenix 1.0.0 e outros plugins:

- outro jogador tentando pegar a espada do chão, de um baú de todas as formas de clique e de um baú de morte, e o dono tentando guardá-la em cada tipo de recipiente;
- a busca em mundos com seeds diferentes: começando fora e dentro de uma floresta de cerejeiras, com o servidor derrubado no meio, em um mundo plano, e desligada;
- construir com e sem confirmação, no lugar do jogador e por coordenadas pelo console, todas as recusas, regiões do vane, e desfazer com o terreno comparado bloco a bloco, incluindo uma placa e uma colmeia com a abelha;
- um dragão de verdade ferido por dois jogadores: os dois puderam tirar a espada, embora o jogo só tenha dado o avanço a quem deu o último golpe;
- tirar a espada com cliques reais: duas vezes, com inventário cheio, se afastando, dois jogadores ao mesmo tempo, com reinício no meio, e com o servidor derrubado logo após a entrega;
- um Wither ferido por três jogadores: só quem usou a própria Excalibur pôde despertá-la;
- despertar com cliques reais: antes da hora, sem estrela, guardando a espada, se afastando, com reinício no meio, e com o servidor derrubado logo depois;
- quebrar, colocar, baldes, explosões, pistões, água, lava, ejetores, areia caindo, fogo e crescimento acelerado de plantas no santuário;
- dano, espera entre golpes, desgaste, a espada na mão de outro jogador, e o giro com 9 tipos de monstros ao lado de 15 criaturas e situações que ele deve poupar;
- bancada, fabricador, rebolo, mesa de ferraria, bigorna, alto-forno, e perder a espada no vazio.

Nada roda enquanto a espada não está em uso. Um giro custa o que o próprio jogo gasta para ferir cada monstro: cerca de 5 a 12 ms para 10 zumbis em um computador de mesa.

Conferido no jogo, em um mundo de teste: tirar a espada da pedra, despertá-la e a aparência das duas. Limpar os encantamentos no rebolo foi testado só com jogadores simulados.

## Licença

[MIT](LICENSE)
