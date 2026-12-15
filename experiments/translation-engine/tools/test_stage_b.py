import collections
"""Authored development regressions fixed before first real-pack frozen run."""
import argparse,json,subprocess
from pathlib import Path
p=argparse.ArgumentParser();p.add_argument("--cli",type=Path,required=True);p.add_argument("--pack",type=Path,required=True);p.add_argument("--out",type=Path,required=True);a=p.parse_args()
cases=[
("es","pt-BR","Yo leo el libro.","Eu leio o livro."),
("pt-BR","es","Eu leio o livro.","Yo leo el libro."),
("es","pt-BR","Ella compra la leche.","Ela compra o leite."),
("pt-BR","es","Ela compra o leite.","Ella compra la leche."),
("es","pt-BR","Yo leí el libro.","Eu li o livro."),
("pt-BR","es","Eu li o livro.","Yo leí el libro."),
("es","pt-BR","Ella escribirá una carta.","Ela escreverá uma carta."),
("pt-BR","es","Ela escreverá uma carta.","Ella escribirá una carta."),
("es","pt-BR","Nosotros no dormimos ayer.","Nós não dormimos ontem."),
("pt-BR","es","Nós não dormimos ontem.","Nosotros no dormimos ayer."),
("es","pt-BR","Yo vuelvo a leer el libro.","Eu volto a ler o livro."),
("pt-BR","es","Eu volto a ler o livro.","Yo vuelvo a leer el libro."),
("es","pt-BR","Yo trabajo.","Eu trabalho."),
("pt-BR","es","Eu trabalho.","Yo trabajo."),
("es","pt-BR","El trabajo es interesante.","O trabalho é interessante."),
("pt-BR","es","O trabalho é interessante.","El trabajo es interesante."),
("es","pt-BR","Ella me ve.","Ela me vê."),
("pt-BR","es","Ela me vê.","Ella me ve."),
("es","pt-BR","Yo necesito la llave.","Eu preciso da chave."),
("pt-BR","es","Eu preciso da chave.","Yo necesito la llave."),
("es","pt-BR","Yo leo el libro porque ella trabaja.","Eu leio o livro porque ela trabalha."),
("pt-BR","es","Eu leio o livro porque ela trabalha.","Yo leo el libro porque ella trabaja."),
("es","pt-BR","¿Tú lees el libro?","Você lê o livro?"),
("pt-BR","es","Você lê o livro?","¿Tú lees el libro?"),
("es","pt-BR","Yo vivo en la ciudad.","Eu vivo na cidade."),
("pt-BR","es","Eu vivo na cidade.","Yo vivo en la ciudad."),
("es","pt-BR","Ella trabaja en el hospital.","Ela trabalha no hospital."),
("pt-BR","es","Ela trabalha no hospital.","Ella trabaja en el hospital."),
("es","pt-BR","Nosotros estamos felices.","Nós estamos felizes."),
("pt-BR","es","Nós estamos felizes.","Nosotros estamos felices."),
("es","pt-BR","Yo estoy feliz.","Eu estou feliz."),
("pt-BR","es","Eu estou feliz.","Yo estoy feliz."),
("es","pt-BR","Yo vivo en el libro.",None),
("pt-BR","es","Eu vivo em a cidade.",None),
("es","pt-BR","Me gusta el libro.","Eu gosto do livro."),
("pt-BR","es","Eu gosto do livro.","Me gusta el libro."),
("es","pt-BR","No me gustan los libros.","Eu não gosto dos livros."),
("pt-BR","es","Eu não gosto dos livros.","No me gustan los libros."),
("es","pt-BR","Me gusta los libros.",None),
("es","pt-BR","Yo gusto el libro.",None),
("es","pt-BR","Yo quiero leer el libro.","Eu quero ler o livro."),
("pt-BR","es","Eu quero ler o livro.","Yo quiero leer el libro."),
("es","pt-BR","Ella puede abrir la puerta.","Ela pode abrir a porta."),
("pt-BR","es","Ela pode abrir a porta.","Ella puede abrir la puerta."),
("es","pt-BR","Yo voy a comprar el pan.","Eu vou comprar o pão."),
("pt-BR","es","Eu vou comprar o pão.","Yo voy a comprar el pan."),
("es","pt-BR","No quiero beber el café.","Eu não quero beber o café."),
("pt-BR","es","Não quero beber o café.","Yo no quiero beber el café."),
("es","pt-BR","Yo no puedo leer el libro.","Eu não posso ler o livro."),
("pt-BR","es","Eu não posso ler o livro.","Yo no puedo leer el libro."),
("es","pt-BR","Ella podía abrir la puerta.","Ela podia abrir a porta."),
("pt-BR","es","Ela podia abrir a porta.","Ella podía abrir la puerta."),
("es","pt-BR","¿Lees el libro?","Você lê o livro?"),
("pt-BR","es","Leio o livro.","Yo leo el libro."),
("es","pt-BR","Yo puedo lees el libro.",None),
("es","pt-BR","Ella puede abrir el café.",None),
("es","pt-BR","Yo voy comprar el pan.",None),
("es","pt-BR","¿Dónde trabajas?","Onde você trabalha?"),
("pt-BR","es","Onde você trabalha?","¿Dónde trabajas?"),
("es","pt-BR","¿Cuándo escribirá ella una carta?","Quando ela escreverá uma carta?"),
("pt-BR","es","Quando ela escreverá uma carta?","¿Cuándo escribirá ella una carta?"),
("es","pt-BR","¿Por qué no lee ella el libro?","Por que ela não lê o livro?"),
("pt-BR","es","Por que ela não lê o livro?","¿Por qué no lee ella el libro?"),
("es","pt-BR","¿Dónde tú trabajas en la ciudad?",None),
("pt-BR","es","Quando ela escreverá uma carta amanhã?",None),
("es","pt-BR","Dónde tú trabajas.",None),
("es","pt-BR","Yo estoy leyendo el libro.","Eu estou lendo o livro."),
("pt-BR","es","Eu estou lendo o livro.","Yo estoy leyendo el libro."),
("es","pt-BR","Ella estaba durmiendo.","Ela estava dormindo."),
("pt-BR","es","Ela estava dormindo.","Ella estaba durmiendo."),
("es","pt-BR","Yo no estoy abriendo la puerta.","Eu não estou abrindo a porta."),
("pt-BR","es","Eu não estou abrindo a porta.","Yo no estoy abriendo la puerta."),
("es","pt-BR","Yo voy a comprar el pan mañana.","Eu vou comprar o pão amanhã."),
("pt-BR","es","Eu vou comprar o pão amanhã.","Yo voy a comprar el pan mañana."),
("es","pt-BR","Yo estoy leer el libro.",None),
("pt-BR","es","Eu estou ler o livro.",None),
("es","pt-BR","Yo puedo leyendo el libro.",None),
("es","pt-BR","Yo leyendo el libro.",None),
("es","pt-BR","Yo estoy leyéndolo.",None),
("es","pt-BR","Yo estoy abriéndome la puerta.",None),
("es","pt-BR","Ella estaba durmiéndose.",None),
("es","pt-BR","Yo estornudo.","Eu espirro."),
("pt-BR","es","Eu espirro.","Yo estornudo."),
("es","pt-BR","Yo sudo.","Eu suo."),
("pt-BR","es","Eu suo.","Yo sudo."),
("es","pt-BR","Yo compra el libro.",None),
("es","pt-BR","Yo leo el leche.",None),
("pt-BR","es","Eu leio a leite.",None),
("es","pt-BR","Yo leo el coche.",None),
("pt-BR","es","Eu leio o carro.",None),
("es","pt-BR","Yo leo el gato.",None),
("es","pt-BR","Nosotros compramos el libro.",None), # PRS/PFV ambiguity
("pt-BR","es","Nós compramos o livro.",None),
("es","pt-BR","Yo leo el libro. Ella duerme.","Eu leio o livro. Ela dorme."),
("es","pt-BR","Yo leo 5 libros.","Eu leio 5 livros."), # now typed numeric NP; old-pack replay remains unchanged
("pt-BR","es","Eu preciso de o livro.",None),
# New development grammar families; independently authored, not selected from frozen rows.
("es","pt-BR","Yo leo mi libro.","Eu leio meu livro."),
("pt-BR","es","Eu leio meu livro.","Yo leo mi libro."),
("es","pt-BR","Ella no compra mi leche.","Ela não compra meu leite."),
("pt-BR","es","Ela não compra meu leite.","Ella no compra mi leche."),
("es","pt-BR","Ella compra nuestra mesa.","Ela compra nossa mesa."),
("pt-BR","es","Ela compra nossa mesa.","Ella compra nuestra mesa."),
("es","pt-BR","Yo abro esta puerta.","Eu abro esta porta."),
("pt-BR","es","Eu abro esta porta.","Yo abro esta puerta."),
("es","pt-BR","Ella compra aquella leche.","Ela compra aquele leite."),
("pt-BR","es","Ela compra aquele leite.","Ella compra aquella leche."),
("es","pt-BR","Esta carta es un documento.","Esta carta é um documento."),
("pt-BR","es","Esta carta é um documento.","Esta carta es un documento."),
("es","pt-BR","Este libro no es mi documento.","Este livro não é meu documento."),
("pt-BR","es","Este livro não é meu documento.","Este libro no es mi documento."),
("es","pt-BR","Ella ve al amigo.","Ela vê o amigo."),
("pt-BR","es","Ela vê o amigo.","Ella ve al amigo."),
("es","pt-BR","Ella no ve a mi amigo.","Ela não vê meu amigo."),
("pt-BR","es","Ela não vê meu amigo.","Ella no ve a mi amigo."),
("es","pt-BR","Ella encuentra al amigo.","Ela encontra o amigo."),
("pt-BR","es","Ela encontra o amigo.","Ella encuentra al amigo."),
("es","pt-BR","Ella me encuentra.","Ela me encontra."),
("pt-BR","es","Ela me encontra.","Ella me encuentra."),
("es","pt-BR","Ella no nos oye.","Ela não nos ouve."),
("pt-BR","es","Ela não nos ouve.","Ella no nos oye."),
("es","pt-BR","Ayer, yo leí el libro.","Ontem, eu li o livro."),
("pt-BR","es","Ontem, eu li o livro.","Ayer, yo leí el libro."),
("es","pt-BR","Yo leo el libro, y ella duerme.","Eu leio o livro, e ela dorme."),
("pt-BR","es","Eu leio o livro, e ela dorme.","Yo leo el libro, y ella duerme."),
("es","pt-BR","Yo leo mis libros nuevos.","Eu leio meus livros novos."),
("pt-BR","es","Eu leio meus livros novos.","Yo leo mis libros nuevos."),
("es","pt-BR","Yo leo mi libros.",None),
("pt-BR","es","Eu leio minhas livros.",None),
("es","pt-BR","Ella compra nuestra leche nuevo.",None),
("pt-BR","es","Ela compra nosso leite nova.",None),
("es","pt-BR","Yo leo su libro.",None),
("pt-BR","es","Eu leio seu livro.",None),
("es","pt-BR","Ella ve el amigo.",None),
("es","pt-BR","Ella ve a el amigo.",None),
("es","pt-BR","Ella ve al libro.",None),
("pt-BR","es","Ela vê um amigo.",None),
("es","pt-BR","Yo me encuentro.",None),
("es","pt-BR","Yo leo, el libro.",None),
("es","pt-BR","Yo leo el libro, nuevo.",None),
("es","pt-BR","Ayer, yo leo el libro.",None),
("es","pt-BR","Yo leo el libro, ella duerme.",None),
("es","pt-BR","Yo soy los amigos.",None),
("es","pt-BR","Ella compra el autobús.","Ela compra o ônibus."),
("pt-BR","es","Ela compra o ônibus.","Ella compra el autobús."),
("es","pt-BR","Yo no compraré el autobús.","Eu não comprarei o ônibus."),
("pt-BR","es","Eu não comprarei o ônibus.","Yo no compraré el autobús."),
("es","pt-BR","Yo leo el autobús.",None),
("pt-BR","es","Eu leio o ônibus.",None),
# Class-level lexical-risk regressions from the compiled WordNet inventory,
# not frozen reference sentences. Automatic human-role mappings require
# explicit directional curation, even if a single synset is shared.
("es","pt-BR","Yo soy un almirante.",None),
("pt-BR","es","Eu sou um almirante.",None),
("es","pt-BR","Ella ve al artillero.",None),
("pt-BR","es","Ela vê o artilheiro.",None),
("es","pt-BR","Yo soy una persona.","Eu sou uma pessoa."),
("pt-BR","es","Eu sou uma pessoa.","Yo soy una persona."),
# Productive finite indicative complement; authored independently of the frozen corpus.
("es","pt-BR","Yo pienso que ella trabaja.","Eu penso que ela trabalha."),
("pt-BR","es","Eu penso que ela trabalha.","Yo pienso que ella trabaja."),
("es","pt-BR","Ella sabe que yo leo el libro.","Ela sabe que eu leio o livro."),
("pt-BR","es","Ela sabe que eu leio o livro.","Ella sabe que yo leo el libro."),
("es","pt-BR","Yo pienso que ella no compra la leche.","Eu penso que ela não compra o leite."),
("pt-BR","es","Eu penso que ela não compra o leite.","Yo pienso que ella no compra la leche."),
("es","pt-BR","Ella pensará que yo estoy durmiendo.","Ela pensará que eu estou dormindo."),
("pt-BR","es","Ela pensará que eu estou dormindo.","Ella pensará que yo estoy durmiendo."),
("es","pt-BR","Pienso que ella abre la puerta.","Eu penso que ela abre a porta."),
("pt-BR","es","Penso que ela abre a porta.","Yo pienso que ella abre la puerta."),
("es","pt-BR","Yo pienso que los amigos trabajan.","Eu penso que os amigos trabalham."),
("pt-BR","es","Eu penso que os amigos trabalham.","Yo pienso que los amigos trabajan."),
("es","pt-BR","Yo no pienso que ella trabaja.",None),
("pt-BR","es","Eu não penso que ela trabalha.",None),
("es","pt-BR","Yo leo que ella trabaja.",None),
("pt-BR","es","Eu leio que ela trabalha.",None),
("es","pt-BR","Yo pienso que ella trabajan.",None),
("pt-BR","es","Eu penso que ela trabalham.",None),
("es","pt-BR","Yo pienso que trabajo.",None),
("pt-BR","es","Eu penso que trabalho.",None),
("es","pt-BR","Pensaba que ella trabaja.",None),
("es","pt-BR","Yo pienso, que ella trabaja.",None),
("es","pt-BR","Yo pienso que ella piensa que él trabaja.","Eu penso que ela pensa que ele trabalha."),
("es","pt-BR","Yo pienso que.",None),
("es","pt-BR","Me gusta el libro que ella trabaja.",None),
("pt-BR","es","Pensava que ela trabalha.",None),
("es","pt-BR","Ella afirma que yo no duermo.","Ela afirma que eu não durmo."),
("pt-BR","es","Ela afirma que eu não durmo.","Ella afirma que yo no duermo."),
("es","pt-BR","Yo imagino que ella lee la carta.","Eu imagino que ela lê a carta."),
("pt-BR","es","Eu imagino que ela lê a carta.","Yo imagino que ella lee la carta."),
# Frequency adverbs compose with existing tense, agreement and argument frames.
("es","pt-BR","Ella siempre lee la carta.","Ela sempre lê a carta."),
("pt-BR","es","Ela sempre lê a carta.","Ella siempre lee la carta."),
("es","pt-BR","Nunca compro leche.","Eu nunca compro leite."),
("pt-BR","es","Nunca compro leite.","Yo nunca compro leche."),
("es","pt-BR","Ella a veces trabaja.","Ela às vezes trabalha."),
("pt-BR","es","Ela às vezes trabalha.","Ella a veces trabaja."),
("es","pt-BR","Yo a menudo abro la ventana.","Eu frequentemente abro a janela."),
("pt-BR","es","Eu frequentemente abro a janela.","Yo a menudo abro la ventana."),
("es","pt-BR","Los amigos raramente duermen.","Os amigos raramente dormem."),
("pt-BR","es","Os amigos raramente dormem.","Los amigos raramente duermen."),
("es","pt-BR","Ella leía la carta siempre.","Ela sempre lia a carta."),
("pt-BR","es","Ela lia a carta sempre.","Ella siempre leía la carta."),
("es","pt-BR","Yo no siempre leo el libro.",None),
("pt-BR","es","Eu não sempre leio o livro.",None),
("es","pt-BR","Yo leo el libro nunca.",None),
("pt-BR","es","Eu leio o livro nunca.",None),
("es","pt-BR","Ella siempre leen la carta.",None),
("pt-BR","es","Ela sempre leem a carta.",None),
("es","pt-BR","Yo siempre puedo leer el libro.",None),
("es","pt-BR","Yo leo el libro siempre nunca.",None),
# Productive path roles and independent lexical combinations; no frozen reference tuning.
("es","pt-BR","Yo voy a la escuela.","Eu vou para a escola."),
("pt-BR","es","Eu vou para a escola.","Yo voy a la escuela."),
("es","pt-BR","Ella llegó al hospital.","Ela chegou ao hospital."),
("pt-BR","es","Ela chegou ao hospital.","Ella llegó al hospital."),
("es","pt-BR","Ella llega a la biblioteca.","Ela chega à biblioteca."),
("pt-BR","es","Ela chega à biblioteca.","Ella llega a la biblioteca."),
("es","pt-BR","Yo vuelvo de la ciudad.","Eu volto da cidade."),
("pt-BR","es","Eu volto da cidade.","Yo vuelvo de la ciudad."),
("es","pt-BR","Ella salió del hotel.","Ela saiu do hotel."),
("pt-BR","es","Ela saiu do hotel.","Ella salió del hotel."),
("es","pt-BR","Yo no viajo al país.","Eu não viajo para o país."),
("pt-BR","es","Eu não viajo para o país.","Yo no viajo al país."),
("es","pt-BR","Ella volverá a casa.","Ela voltará para casa."),
("pt-BR","es","Ela voltará para casa.","Ella volverá a casa."),
("es","pt-BR","Ellos llegan a las escuelas.","Eles chegam às escolas."),
("pt-BR","es","Eles chegam às escolas.","Ellos llegan a las escuelas."),
("es","pt-BR","Ella va a la playa.","Ela vai para a praia."),
("pt-BR","es","Ela vai para a praia.","Ella va a la playa."),
("es","pt-BR","Yo voy a el hospital.",None),
("pt-BR","es","Eu chego a o hospital.",None),
("es","pt-BR","Ella llega al escuela.",None),
("pt-BR","es","Ela chega ao escola.",None),
("es","pt-BR","Ella llega al libro.",None),
("pt-BR","es","Ela chega ao livro.",None),
("es","pt-BR","Yo salgo a la ciudad.",None),
("es","pt-BR","Yo voy.","Eu vou."),
("es","pt-BR","Ella no va a la escuela.","Ela não vai para a escola."),
("pt-BR","es","Ela não vai para a escola.","Ella no va a la escuela."),
("es","pt-BR","Ella lee el libro, pero yo duermo.","Ela lê o livro, mas eu durmo."),
("pt-BR","es","Ela lê o livro, mas eu durmo.","Ella lee el libro, pero yo duermo."),
("es","pt-BR","Yo pinto la puerta.","Eu pinto a porta."),
("pt-BR","es","Eu pinto a porta.","Yo pinto la puerta."),
("es","pt-BR","Ella construye la casa.","Ela constrói a casa."),
("pt-BR","es","Ela constrói a casa.","Ella construye la casa."),
("es","pt-BR","Yo no traduzco el texto.","Eu não traduzo o texto."),
("pt-BR","es","Eu não traduzo o texto.","Yo no traduzco el texto."),
("es","pt-BR","Ella firma la carta.","Ela assina a carta."),
("pt-BR","es","Ela assina a carta.","Ella firma la carta."),
("es","pt-BR","Ella firma la puerta.",None),
("es","pt-BR","Ella tose.","Ela tosse."),
("pt-BR","es","Ela tosse.","Ella tose."),
("es","pt-BR","Ella descansa.","Ela descansa."),
("pt-BR","es","Ela descansa.","Ella descansa."),
("es","pt-BR","Ella entiende que yo trabajo.","Ela entende que eu trabalho."),
("pt-BR","es","Ela entende que eu trabalho.","Ella entiende que yo trabajo."),
# Locative predication and quantified noun phrases.
("es","pt-BR","Ella está en la biblioteca.","Ela está na biblioteca."),
("pt-BR","es","Ela está na biblioteca.","Ella está en la biblioteca."),
("es","pt-BR","El profesor estaba en el hospital.","O professor estava no hospital."),
("pt-BR","es","O professor estava no hospital.","El profesor estaba en el hospital."),
("es","pt-BR","Los amigos no están en casa.","Os amigos não estão em casa."),
("pt-BR","es","Os amigos não estão em casa.","Los amigos no están en casa."),
("es","pt-BR","Ella estará en un hotel.","Ela estará em um hotel."),
("pt-BR","es","Ela estará em um hotel.","Ella estará en un hotel."),
("es","pt-BR","Ella es en la escuela.",None),
("pt-BR","es","Ela é na escola.",None),
("es","pt-BR","Ella está en el libro.",None),
("pt-BR","es","Ela está no escola.",None),
("es","pt-BR","Ella está en el hospital nuevo.","Ela está no hospital novo."),
("pt-BR","es","Ela está no hospital novo.","Ella está en el hospital nuevo."),
("es","pt-BR","Muchos amigos trabajan.","Muitos amigos trabalham."),
("pt-BR","es","Muitos amigos trabalham.","Muchos amigos trabajan."),
("es","pt-BR","Ella compra algunas manzanas.","Ela compra algumas maçãs."),
("pt-BR","es","Ela compra algumas maçãs.","Ella compra algunas manzanas."),
("es","pt-BR","Yo leo pocos libros nuevos.","Eu leio poucos livros novos."),
("pt-BR","es","Eu leio poucos livros novos.","Yo leo pocos libros nuevos."),
("es","pt-BR","Ella no compra varios libros.","Ela não compra vários livros."),
("pt-BR","es","Ela não compra vários livros.","Ella no compra varios libros."),
("es","pt-BR","Cada profesor trabaja.","Cada professor trabalha."),
("pt-BR","es","Cada professor trabalha.","Cada profesor trabaja."),
("es","pt-BR","Muchas amigos trabajan.",None),
("pt-BR","es","Muitas amigos trabalham.",None),
("es","pt-BR","Cada profesores trabajan.",None),
("pt-BR","es","Cada professores trabalham.",None),
("es","pt-BR","Muchos amigos trabaja.",None),
("pt-BR","es","Muitos amigos trabalha.",None),
# Explicit singular reflexive argument binding and Brazilian enclisis.
("es","pt-BR","Yo me lavo.","Eu me lavo."),
("pt-BR","es","Eu me lavo.","Yo me lavo."),
("es","pt-BR","Ella se lava.","Ela se lava."),
("pt-BR","es","Ela se lava.","Ella se lava."),
("es","pt-BR","Tú te lavas.","Você se lava."),
("pt-BR","es","Você se lava.","Tú te lavas."),
("es","pt-BR","Ella no se peina.","Ela não se penteia."),
("pt-BR","es","Ela não se penteia.","Ella no se peina."),
("es","pt-BR","El niño se vistió.","O menino se vestiu."),
("pt-BR","es","O menino se vestiu.","El niño se vistió."),
("es","pt-BR","Ella se secará.","Ela se secará."),
("pt-BR","es","Ela se secará.","Ella se secará."),
("pt-BR","es","Ela lavou-se.","Ella se lavó."),
("pt-BR","es","Eu lavei-me.","Yo me lavé."),
("pt-BR","es","Você vestiu-se.","Tú te vestiste."),
("pt-BR","es","Ela não lavou-se.",None),
("pt-BR","es","Ela lavou - se.",None),
("pt-BR","es","Ela lavou-se-me.",None),
("es","pt-BR","Ella lavó-se.",None),
("es","pt-BR","Ella se lava la mano.",None),
("pt-BR","es","Ela se lava a mão.",None),
("es","pt-BR","Ellos se lavan.",None),
("pt-BR","es","Eles se lavam.",None),
("es","pt-BR","La puerta se lava.",None),
("pt-BR","es","A porta se lava.",None),
("es","pt-BR","Ella te lava.",None),
("pt-BR","es","Ela se vê.",None),
("es","pt-BR","Ella se lavan.",None),
("es","pt-BR","Yo se lavo.",None),
("es","pt-BR","Ella me ve.","Ela me vê."),
("pt-BR","es","Ela me vê.","Ella me ve."),
# Distinct second-person object, not reflexive or inferred subject binding.
("es","pt-BR","Yo te veo.","Eu te vejo."),
("pt-BR","es","Eu te vejo.","Yo te veo."),
("es","pt-BR","Ella no te ve.","Ela não te vê."),
("pt-BR","es","Ela não te vê.","Ella no te ve."),
("pt-BR","es","Eu vejo-te.","Yo te veo."),
("es","pt-BR","Tú te ves.",None),
("pt-BR","es","Você te vê.",None),
("es","pt-BR","Te ve.",None),
("pt-BR","es","Te vê.",None),
# One typed, bounded human possessive modifier and full clause-chain composition.
("es","pt-BR","Yo leo el libro del profesor.","Eu leio o livro do professor."),
("pt-BR","es","Eu leio o livro do professor.","Yo leo el libro del profesor."),
("es","pt-BR","La casa de la profesora es grande.","A casa da professora é grande."),
("pt-BR","es","A casa da professora é grande.","La casa de la profesora es grande."),
("es","pt-BR","Ella no abre la caja del niño.","Ela não abre a caixa do menino."),
("pt-BR","es","Ela não abre a caixa do menino.","Ella no abre la caja del niño."),
("es","pt-BR","Ella compra los libros de los amigos.","Ela compra os livros dos amigos."),
("pt-BR","es","Ela compra os livros dos amigos.","Ella compra los libros de los amigos."),
("es","pt-BR","Yo leo el libro de el profesor.",None),
("pt-BR","es","Eu leio o livro de o professor.",None),
("es","pt-BR","Yo leo el libro del profesora.",None),
("pt-BR","es","Eu leio o livro do professora.",None),
("es","pt-BR","Yo leo el libro del profesor de la mujer.",None),
("es","pt-BR","Yo leo el libro del hospital.",None),
("es","pt-BR","Ella trabaja y yo duermo y él lee.","Ela trabalha e eu durmo e ele lê."),
("pt-BR","es","Ela trabalha e eu durmo e ele lê.","Ella trabaja y yo duermo y él lee."),
("es","pt-BR","Ella no trabaja y yo leo el libro y ellos duermen.","Ela não trabalha e eu leio o livro e eles dormem."),
("pt-BR","es","Ela não trabalha e eu leio o livro e eles dormem.","Ella no trabaja y yo leo el libro y ellos duermen."),
("es","pt-BR","Ella trabaja y yo duermo porque él lee.",None),
("es","pt-BR","Ella trabaja porque yo duermo y él lee.",None),
("pt-BR","es","Ela trabalha porque eu durmo e ele lê.",None),
("es","pt-BR","Ella trabaja y yo duermo mientras él lee.",None),
("pt-BR","es","Ela trabalha e eu durmo enquanto ele lê.",None),
("pt-BR","es","Ela trabalha e eu durmo porque ele lê.",None),
("es","pt-BR","Ella trabaja y duermo y él lee.",None),
("es","pt-BR","Ella trabaja y yo duermen y él lee.",None),
# Conditional morphology and mood-selecting finite complement.
("es","pt-BR","Ella compraría el libro.","Ela compraria o livro."),
("pt-BR","es","Ela compraria o livro.","Ella compraría el libro."),
("es","pt-BR","Nosotros leeríamos la carta.","Nós leríamos a carta."),
("pt-BR","es","Nós leríamos a carta.","Nosotros leeríamos la carta."),
("es","pt-BR","Ella no dormiría.","Ela não dormiria."),
("pt-BR","es","Ela não dormiria.","Ella no dormiría."),
("es","pt-BR","Yo quiero que ella trabaje.","Eu quero que ela trabalhe."),
("pt-BR","es","Eu quero que ela trabalhe.","Yo quiero que ella trabaje."),
("es","pt-BR","Ella quiere que yo lea el libro.","Ela quer que eu leia o livro."),
("pt-BR","es","Ela quer que eu leia o livro.","Ella quiere que yo lea el libro."),
("es","pt-BR","Ella quiere que nosotros no compremos la leche.","Ela quer que nós não compremos o leite."),
("pt-BR","es","Ela quer que nós não compremos o leite.","Ella quiere que nosotros no compremos la leche."),
("es","pt-BR","Ella prefiere que yo duerma.","Ela prefere que eu durma."),
("pt-BR","es","Ela prefere que eu durma.","Ella prefiere que yo duerma."),
("es","pt-BR","Yo quiero que ella trabaja.",None),
("pt-BR","es","Eu quero que ela trabalha.",None),
("es","pt-BR","Yo pienso que ella trabaje.",None),
("pt-BR","es","Eu penso que ela trabalhe.",None),
("es","pt-BR","Ella trabaje.",None),
("pt-BR","es","Ela trabalhe.",None),
("es","pt-BR","Ella quería que yo lea el libro.",None),
("pt-BR","es","Ela queria que eu leia o livro.",None),
("es","pt-BR","Yo quiero que ella trabajen.",None),
("pt-BR","es","Eu quero que ela trabalhem.",None),
("es","pt-BR","Yo quiero que trabaje.",None),
# Full noun phrase coordination; both noun phrases and all clauses must resolve.
("es","pt-BR","El profesor y la profesora trabajan.","O professor e a professora trabalham."),
("pt-BR","es","O professor e a professora trabalham.","El profesor y la profesora trabajan."),
("es","pt-BR","La madre y la hermana no duermen.","A mãe e a irmã não dormem."),
("pt-BR","es","A mãe e a irmã não dormem.","La madre y la hermana no duermen."),
# Purchase of a correspondence letter lacks an admitted purchase frame.
# Retain the formerly failed cases as explicit abstention regressions,
# alongside ordinary independently supported purchase objects.
("es","pt-BR","Ella compra el libro y la carta.",None),
("pt-BR","es","Ela compra o livro e a carta.",None),
("es","pt-BR","Ella compra el libro y la manzana.","Ela compra o livro e a maçã."),
("pt-BR","es","Ela compra o livro e a maçã.","Ella compra el libro y la manzana."),
("es","pt-BR","Ella lee el libro y la carta.","Ela lê o livro e a carta."),
("pt-BR","es","Ela lê o livro e a carta.","Ella lee el libro y la carta."),
("es","pt-BR","Ella lee el libro y la carta y yo duermo.","Ela lê o livro e a carta e eu durmo."),
("pt-BR","es","Ela lê o livro e a carta e eu durmo.","Ella lee el libro y la carta y yo duermo."),
("es","pt-BR","El profesor y la profesora trabaja.",None),
("pt-BR","es","O professor e a professora trabalha.",None),
("es","pt-BR","Ella lee el libro y la ventana.",None),
("pt-BR","es","Ela lê o livro e a janela.",None),
("es","pt-BR","Ella lee el libro y carta.",None),
("es","pt-BR","Ella lee el libro y la carta del profesor.",None),
("es","pt-BR","Ella lee el libro y.",None),
# Third-person pro-drop preserves unknown referent and grammatical number.
("es","pt-BR","Compró el libro.","Comprou o livro."),
("pt-BR","es","Comprou o livro.","Compró el libro."),
("es","pt-BR","Trabajarán mañana.","Trabalharão amanhã."),
("pt-BR","es","Trabalharão amanhã.","Trabajarán mañana."),
("es","pt-BR","Leen el libro.","Leem o livro."),
("pt-BR","es","Leem o livro.","Leen el libro."),
("es","pt-BR","No trabaja.","Não trabalha."),
("pt-BR","es","Não trabalha.","No trabaja."),
("es","pt-BR","¿Dónde trabaja?","Onde trabalha?"),
("pt-BR","es","Onde trabalha?","¿Dónde trabaja?"),
("es","pt-BR","Trabaja.",None),
("pt-BR","es","Trabalha.",None),
("es","pt-BR","Leía el libro.",None),
("pt-BR","es","Lia o livro.",None),
("es","pt-BR","Compraría el libro.",None),
("pt-BR","es","Compraria o livro.",None),
("es","pt-BR","Yo pienso que trabaja.",None),
("pt-BR","es","Eu penso que trabalha.",None),
# All-or-nothing passage translation, independent of the frozen corpus.
("pt-BR","es","Eu leio o livro. Ela dorme.","Yo leo el libro. Ella duerme."),
("es","pt-BR","¿Tú lees el libro? Ella trabaja.","Você lê o livro? Ela trabalha."),
("pt-BR","es","Você lê o livro? Ela trabalha.","¿Tú lees el libro? Ella trabaja."),
("es","pt-BR","Yo leo el libro. Ella trabaja. Nosotros dormimos ayer.","Eu leio o livro. Ela trabalha. Nós dormimos ontem."),
("es","pt-BR","Yo leo el libro. Ella lee la ventana.",None),
("pt-BR","es","Eu leio o livro. Ela lê a janela.",None),
("es","pt-BR","Yo leo el libro. ella duerme.",None),
("es","pt-BR","Yo leo el libro.Ella duerme.",None),
("es","pt-BR","Yo leo el libro... Ella duerme.",None),
("es","pt-BR","Yo leo el libro. Ella duerme. Yo trabajo. Ella lee el libro. Yo duermo.",None),
# Impersonal existence and scalar adjective scope; original development examples.
("es","pt-BR","Hay un libro.","Há um livro."),
("pt-BR","es","Há um livro.","Hay un libro."),
("es","pt-BR","No hay agua.","Não há água."),
("pt-BR","es","Não há água.","No hay agua."),
("es","pt-BR","Había muchas manzanas.","Havia muitas maçãs."),
("pt-BR","es","Havia muitas maçãs.","Había muchas manzanas."),
("es","pt-BR","Habrá algunos profesores.","Haverá alguns professores."),
("pt-BR","es","Haverá alguns professores.","Habrá algunos profesores."),
("es","pt-BR","Hubo una carta.","Houve uma carta."),
("pt-BR","es","Houve uma carta.","Hubo una carta."),
("es","pt-BR","¿Hay leche?","Há leite?"),
("pt-BR","es","Há leite?","¿Hay leche?"),
("es","pt-BR","Mañana, habrá libros.","Amanhã, haverá livros."),
("pt-BR","es","Amanhã, haverá livros.","Mañana, habrá libros."),
("es","pt-BR","Hay el libro.",None),
("pt-BR","es","Há o livro.",None),
("es","pt-BR","Yo hay libros.",None),
("pt-BR","es","Eu há livros.",None),
("es","pt-BR","Hay.",None),
("es","pt-BR","Hay muchos manzanas.",None),
("pt-BR","es","Há muitos maçãs.",None),
("es","pt-BR","Ella está muy cansada.","Ela está muito cansada."),
("pt-BR","es","Ela está muito cansada.","Ella está muy cansada."),
("es","pt-BR","Los libros son demasiado caros.","Os livros são demasiado caros."),
("pt-BR","es","Os livros são demasiado caros.","Los libros son demasiado caros."),
("es","pt-BR","Ella no está muy triste.","Ela não está muito triste."),
("pt-BR","es","Ela não está muito triste.","Ella no está muy triste."),
("es","pt-BR","El libro es poco interesante.","O livro é pouco interessante."),
("pt-BR","es","O livro é pouco interessante.","El libro es poco interesante."),
("es","pt-BR","Ella está muy cansado.",None),
("pt-BR","es","Ela está muito cansado.",None),
("es","pt-BR","Muy ella trabaja.",None),
("es","pt-BR","Ella trabaja muy.",None),
("pt-BR","es","Ela trabalha muito.",None),
("es","pt-BR","Ella está muy.",None),
# Numeric values remain verbatim; lexical recognition metrics exclude them.
("pt-BR","es","Eu leio 5 livros.","Yo leo 5 libros."),
("es","pt-BR","Ella compra 1 manzana.","Ela compra 1 maçã."),
("pt-BR","es","Ela compra 1 maçã.","Ella compra 1 manzana."),
("es","pt-BR","3 amigos trabajan.","3 amigos trabalham."),
("pt-BR","es","3 amigos trabalham.","3 amigos trabajan."),
("es","pt-BR","No hay 2 libros.","Não há 2 livros."),
("pt-BR","es","Não há 2 livros.","No hay 2 libros."),
("es","pt-BR","Ella tiene 0 libros.","Ela tem 0 livros."),
("pt-BR","es","Ela tem 0 livros.","Ella tiene 0 libros."),
("es","pt-BR","Ella lee 2 libros nuevos.","Ela lê 2 livros novos."),
("pt-BR","es","Ela lê 2 livros novos.","Ella lee 2 libros nuevos."),
("es","pt-BR","1 amigos trabajan.",None),
("pt-BR","es","1 amigos trabalham.",None),
("es","pt-BR","3 amigos trabaja.",None),
("es","pt-BR","Ella compra 2 manzana.",None),
("pt-BR","es","Ela compra 2 maçã.",None),
("es","pt-BR","Ella compra 01 manzana.",None),
("es","pt-BR","Ella compra 2,5 manzanas.",None),
("pt-BR","es","Ela compra 2.5 maçãs.",None),
("es","pt-BR","Ella compra 2manzanas.",None),
("pt-BR","es","Ela compra 2a maçãs.",None),
("es","pt-BR","Hay leer el libro.",None),
("pt-BR","es","Há ler o livro.",None),
("pt-BR","es","Eu penso que ela pensa que ele trabalha.","Yo pienso que ella piensa que él trabaja."),
("es","pt-BR","Ella sabe que yo pienso que él lee.","Ela sabe que eu penso que ele lê."),
("pt-BR","es","Ela sabe que eu penso que ele lê.","Ella sabe que yo pienso que él lee."),
("es","pt-BR","Cuando ella trabaja, yo leo.","Quando ela trabalha, eu leio."),
("pt-BR","es","Quando ela trabalha, eu leio.","Cuando ella trabaja, yo leo."),
("es","pt-BR","Mientras yo leo, ella duerme.","Enquanto eu leio, ela dorme."),
("pt-BR","es","Enquanto eu leio, ela dorme.","Mientras yo leo, ella duerme."),
("es","pt-BR","Yo leo mientras ella duerme.","Eu leio enquanto ela dorme."),
("pt-BR","es","Eu leio enquanto ela dorme.","Yo leo mientras ella duerme."),
("es","pt-BR","Si ella trabaja, yo leo.","Se ela trabalha, eu leio."),
("pt-BR","es","Se ela trabalha, eu leio.","Si ella trabaja, yo leo."),
("es","pt-BR","Yo leo si ella trabaja.","Eu leio se ela trabalha."),
("pt-BR","es","Eu leio se ela trabalha.","Yo leo si ella trabaja."),
("es","pt-BR","Porque ella trabaja, yo leo.","Porque ela trabalha, eu leio."),
("pt-BR","es","Porque ela trabalha, eu leio.","Porque ella trabaja, yo leo."),
("es","pt-BR","Cuando ella trabaja yo leo.",None),
("es","pt-BR","Si ella trabajará, yo leo.",None),
("pt-BR","es","Se ela trabalhará, eu leio.",None),
("es","pt-BR","Yo leo cuando ella trabajará.",None),
("es","pt-BR","Yo pienso que ella quiere que él trabaja.",None),
("es","pt-BR","Yo pienso que ella piensa que él trabajan.",None),
("es","pt-BR","Yo pienso que pienso que él trabaja.",None),
("pt-BR","es","Ela se lava se eu leio.","Ella se lava si yo leo."),
("pt-BR","es","Se ela se lava, eu leio.","Si ella se lava, yo leo."),
("pt-BR","es","Eu leio se ela se lava.","Yo leo si ella se lava."),
("pt-BR","es","Ela se lava se eu leem.",None),
("pt-BR","es","Ela vê-me.","Ella me ve."),
("pt-BR","es","Ela ouve-nos.","Ella nos oye."),
("pt-BR","es","Ela não vê-me.",None),
("pt-BR","es","Ela vê - me.",None),
("pt-BR","es","Ela vê-me-nos.",None),
("pt-BR","es","Nós vemos-nos.",None),
("pt-BR","es","Ela compra-me.",None),
("es","pt-BR","Ella trabaja en el aeropuerto.","Ela trabalha no aeroporto."),
("pt-BR","es","Ela trabalha no aeroporto.","Ella trabaja en el aeropuerto."),
("es","pt-BR","Ella trabaja y lee el libro.","Ela trabalha e lê o livro."),
("pt-BR","es","Ela trabalha e lê o livro.","Ella trabaja y lee el libro."),
("es","pt-BR","Ella canta y duerme.","Ela canta e dorme."),
("pt-BR","es","Ela canta e dorme.","Ella canta y duerme."),
("es","pt-BR","Ella trabaja y lee el libro y duerme.","Ela trabalha e lê o livro e dorme."),
("pt-BR","es","Ela trabalha e lê o livro e dorme.","Ella trabaja y lee el libro y duerme."),
("es","pt-BR","¿Qué lee ella?","O que ela lê?"),
("pt-BR","es","O que ela lê?","¿Qué lee ella?"),
("es","pt-BR","¿Qué compras?","O que você compra?"),
("pt-BR","es","O que você compra?","¿Qué compras?"),
("es","pt-BR","¿Qué lee el niño?","O que o menino lê?"),
("pt-BR","es","O que o menino lê?","¿Qué lee el niño?"),
("es","pt-BR","¿Qué no lee ella?","O que ela não lê?"),
("pt-BR","es","O que ela não lê?","¿Qué no lee ella?"),
("es","pt-BR","¿Qué lee ella el libro?",None),
("pt-BR","es","O que ela lê o livro?",None),
("es","pt-BR","¿Qué lee?",None),
("pt-BR","es","O que lê?",None),
("es","pt-BR","¿Qué trabaja ella?",None),
("pt-BR","es","O que ela trabalha?",None),
("es","pt-BR","Todos los niños leen el libro.","Todos os meninos leem o livro."),
("pt-BR","es","Todos os meninos leem o livro.","Todos los niños leen el libro."),
("es","pt-BR","Ella compra todas las manzanas.","Ela compra todas as maçãs."),
("pt-BR","es","Ela compra todas as maçãs.","Ella compra todas las manzanas."),
("es","pt-BR","Todo niño estudia.","Todo menino estuda."),
("pt-BR","es","Todo menino estuda.","Todo niño estudia."),
("es","pt-BR","Ella no compra ningún libro.","Ela não compra nenhum livro."),
("pt-BR","es","Ela não compra nenhum livro.","Ella no compra ningún libro."),
("es","pt-BR","Ningún niño lee el libro.","Nenhum menino lê o livro."),
("pt-BR","es","Nenhum menino lê o livro.","Ningún niño lee el libro."),
("es","pt-BR","No hay ninguna carta.","Não há nenhuma carta."),
("pt-BR","es","Não há nenhuma carta.","No hay ninguna carta."),
("es","pt-BR","Ella compra ningún libro.",None),
("pt-BR","es","Ela compra nenhum livro.",None),
("es","pt-BR","Hay ningún libro.",None),
("pt-BR","es","Há nenhum livro.",None),
("es","pt-BR","Ningún niño no lee el libro.",None),
("pt-BR","es","Nenhum menino não lê o livro.",None),
("es","pt-BR","Todos los niño leen.",None),
("pt-BR","es","Todos os menino leem.",None),
("es","pt-BR","Todo el niño estudia.",None),
("pt-BR","es","Todo o menino estuda.",None),
("es","pt-BR","Ella trabaja, y lee el libro.",None),
("pt-BR","es","Ela trabalha, e lê o livro.",None),
("es","pt-BR","Yo había leído el libro.","Eu tinha lido o livro."),
("pt-BR","es","Eu tinha lido o livro.","Yo había leído el libro."),
("es","pt-BR","Ella habría abierto la puerta.","Ela teria aberto a porta."),
("pt-BR","es","Ela teria aberto a porta.","Ella habría abierto la puerta."),
("es","pt-BR","Ellos no habían comprado los libros.","Eles não tinham comprado os livros."),
("pt-BR","es","Eles não tinham comprado os livros.","Ellos no habían comprado los libros."),
("es","pt-BR","Yo he leído el libro.",None),
("pt-BR","es","Eu tenho lido o livro.",None),
("es","pt-BR","Yo había leídos los libros.",None),
("pt-BR","es","Eu tinha lidos os livros.",None),
("es","pt-BR","Yo había leer el libro.",None),
("pt-BR","es","Eu tinha ler o livro.",None),
("es","pt-BR","Había leído el libro.",None),
("pt-BR","es","Tinha lido o livro.",None),
("es","pt-BR","En la biblioteca, ella lee el libro.","Na biblioteca, ela lê o livro."),
("pt-BR","es","Na biblioteca, ela lê o livro.","En la biblioteca, ella lee el libro."),
("es","pt-BR","En el parque, los niños corren.","No parque, os meninos correm."),
("pt-BR","es","No parque, os meninos correm.","En el parque, los niños corren."),
("es","pt-BR","En el libro, ella trabaja.",None),
("pt-BR","es","Em a biblioteca, ela lê o livro.",None),
("es","pt-BR","En la biblioteca, ella lee.",None),
("pt-BR","es","Na biblioteca, ela vai ler o livro.",None),
("es","pt-BR","Ella firma el contrato nuevo.","Ela assina o contrato novo."),
("pt-BR","es","Ela assina o contrato novo.","Ella firma el contrato nuevo."),
("es","pt-BR","Ella escribe una canción.","Ela escreve uma canção."),
("pt-BR","es","Ela escreve uma canção.","Ella escribe una canción."),
("es","pt-BR","Ella recibe una noticia.","Ela recebe uma notícia."),
("pt-BR","es","Ela recebe uma notícia.","Ella recibe una noticia."),
("es","pt-BR","En la oficina, ella firma el desayuno.",None),
("es","pt-BR","Ella quiere verme.","Ela quer me ver."),
("es","pt-BR","Ella me quiere ver.","Ela quer me ver."),
("pt-BR","es","Ela quer me ver.","Ella quiere verme."),
("pt-BR","es","Ela quer ver-me.","Ella quiere verme."),
("es","pt-BR","Ella no puede oírnos.","Ela não pode nos ouvir."),
("pt-BR","es","Ela não pode nos ouvir.","Ella no puede oírnos."),
("es","pt-BR","Tú quieres lavarte.","Você quer se lavar."),
("pt-BR","es","Você quer se lavar.","Tú quieres lavarte."),
("es","pt-BR","Ella quiere verte.","Ela quer te ver."),
("pt-BR","es","Ela quer te ver.","Ella quiere verte."),
("es","pt-BR","Ella me quiere verte.",None),
("es","pt-BR","Ella quiere verme el libro.",None),
("es","pt-BR","Quiere verme.",None),
("es","pt-BR","Yo quiero verme.",None),
("pt-BR","es","Ela quer ver- me.",None),
("pt-BR","es","Ela quer me ver o livro.",None),
("pt-BR","es","Ela tinha me visto.",None),
("es","pt-BR","Ella vive en Canadá.","Ela vive no Canadá."),
("pt-BR","es","Ela vive no Canadá.","Ella vive en Canadá."),
("es","pt-BR","Ella va a Alemania.","Ela vai para a Alemanha."),
("pt-BR","es","Ela vai para a Alemanha.","Ella va a Alemania."),
("es","pt-BR","Ella vuelve de Egipto.","Ela volta do Egito."),
("pt-BR","es","Ela volta do Egito.","Ella vuelve de Egipto."),
("es","pt-BR","En la India, ella lee el libro.","Na Índia, ela lê o livro."),
("pt-BR","es","Na Índia, ela lê o livro.","En la India, ella lee el libro."),
("es","pt-BR","Ella vive de Canadá.",None),
("pt-BR","es","Ela vive em Canadá.",None),
("es","pt-BR","Ella vive en canadá.",None),
("pt-BR","es","Ela lê o Canadá.",None),
("es","pt-BR","La leche fue comprada.","O leite foi comprado."),
("pt-BR","es","O leite foi comprado.","La leche fue comprada."),
("es","pt-BR","Las puertas fueron abiertas.","As portas foram abertas."),
("pt-BR","es","As portas foram abertas.","Las puertas fueron abiertas."),
("es","pt-BR","La leche no fue comprada.","O leite não foi comprado."),
("pt-BR","es","O leite não foi comprado.","La leche no fue comprada."),
("es","pt-BR","La leche fue leído.",None),
("pt-BR","es","As portas foi aberta.",None),
("es","pt-BR","La leche fue leída.",None),
("pt-BR","es","O leite foi lido.",None),
("es","pt-BR","Ella trabajó durante 2 semanas.","Ela trabalhou durante 2 semanas."),
("pt-BR","es","Ela trabalhou durante 2 semanas.","Ella trabajó durante 2 semanas."),
("es","pt-BR","Ella lee el libro durante la semana.","Ela lê o livro durante a semana."),
("pt-BR","es","Ela lê o livro durante a semana.","Ella lee el libro durante la semana."),
("es","pt-BR","Ella trabaja durante el libro.",None),
("pt-BR","es","Ela quer trabalhar durante 2 semanas.",None),
("es","pt-BR","Ella lee el libro o él trabaja.","Ela lê o livro ou ele trabalha."),
("pt-BR","es","Ela lê o livro ou ele trabalha.","Ella lee el libro o él trabaja."),
("es","pt-BR","Ella lee el libro u hoy, él trabaja.","Ela lê o livro ou hoje, ele trabalha."),
("pt-BR","es","Ela lê o livro ou hoje, ele trabalha.","Ella lee el libro u hoy, él trabaja."),
("es","pt-BR","Ella lee el libro u él trabaja.",None),
("es","pt-BR","Ella aprueba el proyecto.","Ela aprova o projeto."),
("pt-BR","es","Ela aprova o projeto.","Ella aprueba el proyecto."),
("es","pt-BR","Ella presenta el informe.","Ela apresenta o relatório."),
("pt-BR","es","Ela apresenta o relatório.","Ella presenta el informe."),
("es","pt-BR","Ella publica la leche.",None),
("es","pt-BR","Cuando ella lea el libro, él escribirá una carta.","Quando ela ler o livro, ele escreverá uma carta."),
("pt-BR","es","Quando ela ler o livro, ele escreverá uma carta.","Cuando ella lea el libro, él escribirá una carta."),
("es","pt-BR","Él escribirá una carta cuando ella lea el libro.","Ele escreverá uma carta quando ela ler o livro."),
("pt-BR","es","Ele escreverá uma carta quando ela ler o livro.","Él escribirá una carta cuando ella lea el libro."),
("es","pt-BR","Cuando ella lee el libro, él escribirá una carta.",None),
("pt-BR","es","Quando ela lê o livro, ele escreverá uma carta.",None),
("pt-BR","es","Ela ler o livro.",None),
("es","pt-BR","La estudiante lee el libro.","A estudante lê o livro."),
("pt-BR","es","A estudante lê o livro.","La estudiante lee el libro."),
("es","pt-BR","El estudiante lee el libro.","O estudante lê o livro."),
("pt-BR","es","O estudante lê o livro.","El estudiante lee el libro."),
("es","pt-BR","Las artistas compran los libros.","As artistas compram os livros."),
("pt-BR","es","As artistas compram os livros.","Las artistas compran los libros."),
("es","pt-BR","Ella ve a la periodista.","Ela vê a jornalista."),
("pt-BR","es","Ela vê a jornalista.","Ella ve a la periodista."),
("es","pt-BR","Ella ve la periodista.",None),
("pt-BR","es","Ela vê uma jornalista.",None),
("es","pt-BR","La estudiante compra el libro nuevo.","A estudante compra o livro novo."),
("es","pt-BR","Ella lee el libro de él.","Ela lê o livro dele."),
("pt-BR","es","Ela lê o livro dele.","Ella lee el libro de él."),
("es","pt-BR","Él encuentra las llaves de ellas.","Ele encontra as chaves delas."),
("pt-BR","es","Ele encontra as chaves delas.","Él encuentra las llaves de ellas."),
("es","pt-BR","Ella lee mi libro de él.",None),
("pt-BR","es","Ela lê o livro de ela.",None),
# Negative imperatives: clause-initial negation + present subjunctive
# with an omitted second/third-person subject. Person is preserved
# morphologically (ES tu -> PT voce, PT voce -> ES usted); affirmative
# imperatives remain indistinguishable from pro-drop indicatives.
("es","pt-BR","No leas el libro.","Não leia o livro."),
("pt-BR","es","Não leia o livro.","No lea el libro."),
("es","pt-BR","No lea el libro.","Não leia o livro."),
("pt-BR","es","Não leia isso.","No lea eso."),
("es","pt-BR","No compres la leche.","Não compre o leite."),
("pt-BR","es","Não compre o leite.","No compre la leche."),
("es","pt-BR","No abras la puerta.","Não abra a porta."),
("pt-BR","es","Não abra a porta.","No abra la puerta."),
("es","pt-BR","No duermas.","Não durma."),
("pt-BR","es","Não durma.","No duerma."),
("pt-BR","es","Não leiam o livro.","No lean el libro."),
("es","pt-BR","No hagas eso.","Não faça isso."),
("es","pt-BR","No leas tú el libro.",None),
("es","pt-BR","No lo compres.",None),
("pt-BR","es","Não leias o livro.",None),
# Post-verbal manner adverbs between a finite transitive verb and its
# object. Admission reuses the closed manner inventory and predicate
# frame gate; frequency and degree adverbs in this position abstain.
("es","pt-BR","Ella lee bien el libro.","Ela lê bem o livro."),
("pt-BR","es","Ela lê bem o livro.","Ella lee bien el libro."),
("es","pt-BR","Yo leo bien el libro.","Eu leio bem o livro."),
("pt-BR","es","Eu leio bem o livro.","Yo leo bien el libro."),
("es","pt-BR","Ella lee rápidamente el libro.","Ela lê rapidamente o livro."),
("pt-BR","es","Ela lê rapidamente o livro.","Ella lee rápidamente el libro."),
("es","pt-BR","Hablas bien inglés.","Você fala bem inglês."),
("pt-BR","es","Você fala bem inglês.","Tú hablas bien inglés."),
("es","pt-BR","Ella lee siempre el libro.",None),
("es","pt-BR","Ella lee muy el libro.",None),
# Authored copular adjective paradigms admitted through the shared
# synset gate, in both directions, with explicit ser/estar class.
("es","pt-BR","Soy flaca.","Eu sou magra."),
("pt-BR","es","Sou magra.","Yo soy flaca."),
("es","pt-BR","Él es flaco.","Ele é magro."),
("pt-BR","es","Ele é magro.","Él es flaco."),
("es","pt-BR","Este lago es profundo.","Este lago é profundo."),
("pt-BR","es","Ele é profundo.","Él es profundo."),
("es","pt-BR","Él es profundo.","Ele é profundo."),
("es","pt-BR","Él es orgulloso.","Ele é orgulhoso."),
("pt-BR","es","Ele é orgulhoso.","Él es orgulloso."),
("es","pt-BR","No soy feo.","Eu não sou feio."),
("pt-BR","es","Não sou feio.","Yo no soy feo."),
("es","pt-BR","Estoy embarazada.","Eu estou grávida."),
("pt-BR","es","Eu estou grávida.","Yo estoy embarazada."),
("es","pt-BR","Él es italiano.","Ele é italiano."),
("pt-BR","es","Ele é italiano.","Él es italiano."),
("es","pt-BR","Él es mejor.","Ele é melhor."),
("pt-BR","es","Ele é melhor.","Él es mejor."),
# Bare duration phrases and anchored time quantities without a
# preposition. Negated duration scope keeps abstaining.
("es","pt-BR","Dormí ocho horas.","Eu dormi oito horas."),
("pt-BR","es","Eu dormi oito horas.","Yo dormí ocho horas."),
("es","pt-BR","Dormí 8 horas.","Eu dormi 8 horas."),
("pt-BR","es","Eu dormi 8 horas.","Yo dormí 8 horas."),
("es","pt-BR","Voy a dormir ocho horas.","Eu vou dormir oito horas."),
("pt-BR","es","Eu vou dormir oito horas.","Yo voy a dormir ocho horas."),
("es","pt-BR","Trabajó dos días.","Trabalhou dois dias."),
("pt-BR","es","Trabalhou dois dias.","Trabajó dos días."),
("es","pt-BR","Ella durmió en el hotel ocho horas.","Ela dormiu no hotel oito horas."),
("pt-BR","es","Ela dormiu no hotel oito horas.","Ella durmió en el hotel ocho horas."),
("es","pt-BR","No dormí ocho horas.",None),
# Embedded clitics under cessative and recent-past auxiliaries.
# Clitic climbing to the finite auxiliary is not admitted for these
# hosts, and an omitted third-person subject requires negation or a
# question as mood evidence against the imperative homograph.
("es","pt-BR","Ella deja de llamarme.","Ela deixa de me chamar."),
("pt-BR","es","Ela deixa de me chamar.","Ella deja de llamarme."),
("pt-BR","es","Ela deixa de chamar-me.","Ella deja de llamarme."),
("es","pt-BR","No deja de llamarme.","Não deixa de me chamar."),
("pt-BR","es","Não deixa de me chamar.","No deja de llamarme."),
("es","pt-BR","Ella acaba de llamarme.","Ela acaba de me chamar."),
("pt-BR","es","Ela acaba de me chamar.","Ella acaba de llamarme."),
("es","pt-BR","Ella deja de verme.","Ela deixa de me ver."),
("es","pt-BR","Deja de llamarme.",None),
("pt-BR","es","Deixa de me chamar.",None),
("es","pt-BR","Me deja de llamar.",None),
# Demonstrative time-of-day phrases with the authored afternoon noun.
# The adverbial tarde (late) reading is unchanged.
("es","pt-BR","Voy a salir esta tarde.","Eu vou sair esta tarde."),
("pt-BR","es","Vou sair esta tarde.","Yo voy a salir esta tarde."),
("es","pt-BR","Ella durmió durante la tarde.","Ela dormiu durante a tarde."),
("pt-BR","es","Ela dormiu durante a tarde.","Ella durmió durante la tarde."),
("es","pt-BR","Llegó tarde.","Chegou tarde."),
("pt-BR","es","Chegou tarde.","Llegó tarde."),
# Demonstrative morning phrases with the authored morning noun.
# The adverbial mañana (tomorrow) reading is unchanged.
("es","pt-BR","Voy a salir esta mañana.","Eu vou sair esta manhã."),
("pt-BR","es","Vou sair esta manhã.","Yo voy a salir esta mañana."),
("es","pt-BR","Ella durmió durante la mañana.","Ela dormiu durante a manhã."),
("pt-BR","es","Ela dormiu durante a manhã.","Ella durmió durante la mañana."),
("es","pt-BR","Voy a salir mañana.","Eu vou sair amanhã."),
("pt-BR","es","Vou sair amanhã.","Yo voy a salir mañana."),
# Deictic pronoun objects with knowledge and UD-attested transitive
# predicates. The Spanish-to-Portuguese hacer transfer is absent from
# the pinned packs, so that direction keeps abstaining.
("es","pt-BR","Ella sabe esto.","Ela sabe isto."),
("pt-BR","es","Ela sabe isso.","Ella sabe eso."),
("es","pt-BR","¿Ustedes sabían eso?","Vocês sabiam isso?"),
("es","pt-BR","Ella hace esto.","Ela faz isto."),
# Frequency phrases: occurrence quantities with an optional per-unit
# time phrase. Negated frequency scope keeps abstaining.
("es","pt-BR","Ellos comen carne una vez por semana.","Eles comem carne uma vez por semana."),
("pt-BR","es","Eles comem carne uma vez por semana.","Ellos comen carne una vez por semana."),
("es","pt-BR","Ella lee el libro una vez.","Ela lê o livro uma vez."),
("pt-BR","es","Ela lê o livro uma vez.","Ella lee el libro una vez."),
("es","pt-BR","Ella durmió dos veces.","Ela dormiu duas vezes."),
("pt-BR","es","Ela dormiu duas vezes.","Ella durmió dos veces."),
("es","pt-BR","No como carne una vez por semana.",None),
# Bare mass objects: authored salt frame for usar and the authored
# alcohol noun with an exact drink frame.
("es","pt-BR","Ella usa sal.","Ela usa sal."),
("pt-BR","es","Ela usa sal.","Ella usa sal."),
("es","pt-BR","Ella no usa sal.","Ela não usa sal."),
("pt-BR","es","Ela não usa sal.","Ella no usa sal."),
("es","pt-BR","Yo bebo alcohol.","Eu bebo álcool."),
("pt-BR","es","Eu bebo álcool.","Yo bebo alcohol."),
# Purpose infinitives after transitive agentive matrices. An
# objectless purpose infinitive composes with any agentive matrix,
# including negated ones; an objectful purpose infinitive with an
# objectful matrix outside sell/study keeps abstaining.
("es","pt-BR","Ella usa sal para cocinar.","Ela usa sal para cozinhar."),
("pt-BR","es","Ela usa sal para cozinhar.","Ella usa sal para cocinar."),
("es","pt-BR","Ella no usa sal para cocinar.","Ela não usa sal para cozinhar."),
("pt-BR","es","Ela não usa sal para cozinhar.","Ella no usa sal para cocinar."),
("es","pt-BR","Ella cocina bien.","Ela cozinha bem."),
("pt-BR","es","Ela cozinha bem.","Ella cocina bien."),
("es","pt-BR","Ella cocina el arroz.","Ela cozinha o arroz."),
("es","pt-BR","Ella usa sal para cocinar la carne.",None),
# Affirmative imperatives in morphologically distinct persons:
# third-person and first-person-plural hortative subjunctives.
# Second-person affirmative subjunctives are not imperatives.
("es","pt-BR","¡Escuchen!","Escutem!"),
("pt-BR","es","Escutem!","¡Escuchen!"),
("es","pt-BR","Hable.","Fale."),
("pt-BR","es","Fale.","Hable."),
("es","pt-BR","¡Hablemos!","Falemos!"),
("pt-BR","es","Falemos!","¡Hablemos!"),
("pt-BR","es","Durma oito horas.","Duerma ocho horas."),
("es","pt-BR","Lea el libro.","Leia o livro."),
("es","pt-BR","Hables.",None),
("pt-BR","es","Fales.",None),
# Saber/conhecer plus a controlled infinitive (know-how), including
# coordinated infinitives sharing the matrix subject. An overt
# object on the first infinitive keeps coordination scope ambiguous.
("es","pt-BR","Ella sabe leer.","Ela sabe ler."),
("pt-BR","es","Ela sabe ler.","Ella sabe leer."),
("es","pt-BR","Ella sabe leer el libro.","Ela sabe ler o livro."),
("pt-BR","es","Ela sabe ler o livro.","Ella sabe leer el libro."),
("es","pt-BR","Él sabe leer y escribir.","Ele sabe ler e escrever."),
("pt-BR","es","Ele sabe ler e escrever.","Él sabe leer y escribir."),
("es","pt-BR","Ella sabe leer el libro y escribir.",None),
# Impersonal evaluatives with an infinitival subject clause. The
# matrix subject is dummy third person; non-evaluative predicative
# adjectives and coordinated infinitives keep abstaining.
("es","pt-BR","Es difícil hablar.","É difícil falar."),
("pt-BR","es","É difícil falar.","Es difícil hablar."),
("es","pt-BR","Es difícil hablar bien inglés.","É difícil falar bem inglês."),
("pt-BR","es","É difícil falar bem inglês.","Es difícil hablar bien inglés."),
("es","pt-BR","Es importante leer el libro.","É importante ler o livro."),
("pt-BR","es","É importante ler o livro.","Es importante leer el libro."),
("es","pt-BR","Es difícil hablar inglés y comer.",None),
("es","pt-BR","Es rojo hablar.",None),
# Additional authored copular adjectives: gorgeous and secret.
("es","pt-BR","La mujer es hermosa.","A mulher é formosa."),
("pt-BR","es","A mulher é formosa.","La mujer es hermosa."),
("es","pt-BR","La mujer hermosa lee.","A mulher formosa lê."),
("pt-BR","es","A mulher formosa lê.","La mujer hermosa lee."),
("es","pt-BR","Es secreto.","É secreto."),
("pt-BR","es","É secreto.","Es secreto."),
# Authored lake/cup/bowl nouns and the available copular adjective.
("pt-BR","es","Este lago é profundo.","Este lago es profundo."),
("es","pt-BR","La taza está sobre la mesa.","A xícara está sobre a mesa."),
("pt-BR","es","A xícara está sobre a mesa.","La taza está sobre la mesa."),
("es","pt-BR","Esto es un tazón.","Isto é uma tigela."),
("pt-BR","es","Isto é uma tigela.","Esto es un tazón."),
("es","pt-BR","¿El servicio está disponible?","O serviço está disponível?"),
("pt-BR","es","O serviço está disponível?","¿El servicio está disponible?"),
("es","pt-BR","Estoy mejor.","Eu estou melhor."),
# Authored Spanish-to-Portuguese hacer transfer from UD-attested
# joint pairs; the reverse direction keeps the udctx pair sense.
("es","pt-BR","Él hace esto.","Ele faz isto."),
("pt-BR","es","Ele faz isso.","Él hace eso."),
("es","pt-BR","Ella hace música.","Ela faz música."),
("pt-BR","es","Ela faz música.","Ella hace música."),
("es","pt-BR","¿Qué estabas haciendo esta mañana?","O que você estava fazendo esta manhã?"),
("es","pt-BR","¿Qué estabas haciendo?","O que você estava fazendo?"),
("pt-BR","es","O que você estava fazendo?","¿Qué estabas haciendo?"),
("es","pt-BR","Ella estaba haciendo esto esta mañana.","Ela estava fazendo isto esta manhã."),
("pt-BR","es","Ela estava fazendo isto esta manhã.","Ella estaba haciendo esto esta mañana."),
("pt-BR","es","Eu estou melhor.","Yo estoy mejor."),
# Modal plus copular nominal complement: desire/ability auxiliaries
# followed by ser/se infinitive and a predicate nominal.
("es","pt-BR","¿Quieres ser mi mujer?","Você quer ser minha mulher?"),
("pt-BR","es","Você quer ser minha mulher?","¿Tú quieres ser mi mujer?"),
("es","pt-BR","Él quiere ser estudiante.","Ele quer ser estudante."),
("pt-BR","es","Ele quer ser estudante.","Él quiere ser estudiante."),
("es","pt-BR","Quieren ser amigos.","Querem ser amigos."),
("es","pt-BR","Él es estudiante.","Ele é estudante."),
("pt-BR","es","Ele é estudante.","Él es estudiante."),
# Directional indicative pro-drop certification: Spanish tiene is
# certified distinct from ten/tenga; Portuguese tem stays ambiguous
# with the tu imperative and keeps abstaining.
("es","pt-BR","Tiene un libro.","Tem um livro."),
("es","pt-BR","Tiene poco dinero.","Tem pouco dinheiro."),
("pt-BR","es","Tem um livro.",None),
("pt-BR","es","Tem pouco dinheiro.",None),
# Bare singular count nouns in direct-object position only
# (indefinite/generic objects); bare subjects keep abstaining.
("es","pt-BR","¿Comes pescado?","Você come peixe?"),
("pt-BR","es","Você come peixe?","¿Tú comes pescado?"),
("es","pt-BR","Estoy buscando trabajo.","Eu estou procurando trabalho."),
("pt-BR","es","Estou procurando trabalho.","Yo estoy buscando trabajo."),
("es","pt-BR","Ella busca trabajo.","Ela procura trabalho."),
("es","pt-BR","Pescado es bueno.",None),
# Speech/knowledge deictic and indefinite objects, remember frames,
# and the intransitive calling activity sense.
("es","pt-BR","No repitas eso.","Não repita isso."),
("pt-BR","es","Não repita isso.","No repita eso."),
("es","pt-BR","Conozco a alguien.","Eu conheço alguém."),
("pt-BR","es","Conheço alguém.","Yo conozco a alguien."),
("es","pt-BR","Recuerdo bien mi infancia.","Eu recordo bem minha infância."),
("es","pt-BR","¿Llamaste?","Você chamou?"),
("es","pt-BR","¿Podemos hablar de eso más tarde?","Nós podemos falar sobre isso mais tarde?"),
("pt-BR","es","Podemos falar sobre isso mais tarde?","¿Nosotros podemos hablar de eso más tarde?"),
("pt-BR","es","Podemos falar sobre isso depois?","¿Nosotros podemos hablar de eso después?"),
("es","pt-BR","Necesitamos un poco de azúcar.",None),
("pt-BR","es","Precisamos de um pouco de açúcar.",None),
("es","pt-BR","Necesito un poco de azúcar.","Eu preciso de um pouco de açúcar."),
("pt-BR","es","Preciso de um pouco de açúcar.","Yo necesito un poco de azúcar."),
("es","pt-BR","Tengo hermanos.","Eu tenho irmãos."),
("pt-BR","es","Tenho irmãos.","Yo tengo hermanos."),
("pt-BR","es","Perdi meu trem.","Yo perdí mi tren."),
("es","pt-BR","Perdí mi tren.","Eu perdi meu trem."),
("pt-BR","es","Eu conheço aquelas meninas.","Yo conozco a aquellas niñas."),
("es","pt-BR","Tiene problemas.","Tem problemas."),
("es","pt-BR","Él bebió un poco.","Ele bebeu um pouco."),
("pt-BR","es","Ele bebeu um pouco.","Él bebió un poco."),
("es","pt-BR","Puedes confiar en él.","Você pode confiar em ele."),
("pt-BR","es","Você pode confiar nele.",None),
("es","pt-BR","Odio estar esperando.","Eu odeio estar esperando."),
("pt-BR","es","Odeio estar esperando.","Yo odio estar esperando."),
("es","pt-BR","Tiene problemas en la escuela.","Tem problemas na escola."),
("pt-BR","es","Ela tem problemas na escola.","Ella tiene problemas en la escuela."),
("es","pt-BR","Odio estar esperando en el aeropuerto.","Eu odeio estar esperando no aeroporto."),
("es","pt-BR","Nadie quiere trabajar.","Ninguém quer trabalhar."),
("pt-BR","es","Ninguém quer trabalhar.","Nadie quiere trabajar."),
("es","pt-BR","Alguien quiere trabajar.","Alguém quer trabalhar."),
("es","pt-BR","Hablaron de varios temas.","Falaram sobre vários temas."),
("pt-BR","es","Falaram sobre vários temas.","Hablaron de varios temas."),
("es","pt-BR","Estoy muy orgulloso de mis padres.","Eu estou muito orgulhoso de meus pais."),
("pt-BR","es","Eu estou muito orgulhoso dos meus pais.","Yo estoy muy orgulloso de mis padres."),
("es","pt-BR","Esta casa tiene dos baños.","Esta casa tem dois banheiros."),
("pt-BR","es","Esta casa tem dois banheiros.","Esta casa tiene dos baños."),
("es","pt-BR","Él bebió tres vasos de agua.","Ele bebeu três copos de água."),
("pt-BR","es","Ele bebeu três copos de água.","Él bebió tres vasos de agua."),
("es","pt-BR","Volveré en una hora.","Eu voltarei em uma hora."),
("pt-BR","es","Eu voltarei em uma hora.","Yo volveré en una hora."),
("es","pt-BR","Él es real.","Ele é real."),
("pt-BR","es","Você é real?","¿Tú eres real?"),
("es","pt-BR","Tengo que buscar mi bolígrafo.","Eu tenho que procurar minha caneta."),
("pt-BR","es","Tenho que procurar minha caneta.","Yo tengo que buscar mi bolígrafo."),
("es","pt-BR","Cerré la canilla.",None),
("pt-BR","es","Fechei a torneira.",None),
("es","pt-BR","No tengo nada que perder.","Eu não tenho nada a perder."),
("pt-BR","es","Não tenho nada a perder.","Yo no tengo nada que perder."),
("es","pt-BR","No tenemos nada de pan.","Nós não temos nada de pão."),
("es","pt-BR","¿Quieres algo de comer?","Você quer algo a comer?"),
("pt-BR","es","Você não tem nada para fazer?","¿Tú no tienes nada que hacer?"),
("es","pt-BR","No tengo nada que ver con ellos.","Eu não tenho nada a ver com eles."),
("pt-BR","es","Não tenho nada a ver com eles.","Yo no tengo nada que ver con ellos."),
("es","pt-BR","¿Cuándo empezaste a estudiar francés?","Quando você começou a estudar francês?"),
("pt-BR","es","Quando você começou a estudar francês?","¿Cuándo empezaste a estudiar francés?"),
("es","pt-BR","Nunca conoceré a alguien como ella.","Eu nunca conhecerei alguém como ela."),
("pt-BR","es","Eu nunca conhecerei alguém como ela.","Yo nunca conoceré a alguien como ella."),
("es","pt-BR","Él siempre quiso estudiar japonés.","Ele sempre quis estudar japonês."),
("pt-BR","es","Ele sempre quis estudar japonês.","Él siempre quiso estudiar japonés."),
("es","pt-BR","Mi hermano habla muy rápido.","Meu irmão fala muito rápido."),
("pt-BR","es","Meu irmão fala muito rápido.","Mi hermano habla muy rápido."),
("pt-BR","es","Falaram de vários temas.","Hablaron de varios temas."),
("es","pt-BR","¿Es difícil comer con palillos chinos?","É difícil comer com pauzinhos chineses?"),
("pt-BR","es","É difícil comer com pauzinhos chineses?","¿Es difícil comer con palillos chinos?"),
("pt-BR","es","Como você me explica isso?","¿Cómo me explicas eso?"),
("pt-BR","es","Como você conheceu os meus pais?","¿Cómo conociste a mis padres?"),
("pt-BR","es","Como é o clima?","¿Cómo es el clima?"),
("es","pt-BR","¿Cómo está el clima?","Como o clima está?"),
("es","pt-BR","Yo sé nadar, pero no me gusta nadar en el río.","Eu sei nadar, mas eu não gosto de nadar no rio."),
("pt-BR","es","Eu sei nadar, mas não gosto de nadar no rio.","Yo sé nadar, pero no me gusta nadar en el río."),
("es","pt-BR","El español es fácil.","O espanhol é fácil."),
("pt-BR","es","O espanhol é fácil.","El español es fácil."),
("es","pt-BR","Soy un humano.","Eu sou um humano."),
("pt-BR","es","Sou um humano.","Yo soy un humano."),
("pt-BR","es","É preciso aprender inglês.","Es preciso aprender inglés."),
("es","pt-BR","Es preciso aprender inglés.","É preciso aprender inglês."),
("es","pt-BR","Hay que aprender inglés.","É preciso aprender inglês."),
("pt-BR","es","Saia do carro!","¡Salga del coche!"),
("es","pt-BR","¡Sal del coche!","Saia do carro!"),
("es","pt-BR","¡Sal de la cama!","Saia da cama!"),
("pt-BR","es","Saia da cama!","¡Salga de la cama!"),
("pt-BR","es","Você não precisa trazer o almoço.","Tú no necesitas traer el almuerzo."),
("es","pt-BR","No necesitas traer tu almuerzo.",None),
("pt-BR","es","Você precisa começar logo.","Tú necesitas empezar pronto."),
("es","pt-BR","¿No te gustan los gatos?","Você não gosta dos gatos?"),
("pt-BR","es","Você não gosta de gatos?","¿No te gustan gatos?"),
("es","pt-BR","En China se habla portugués.","Na China, se fala português."),
("pt-BR","es","Na China se fala português.","En China, se habla portugués."),
("es","pt-BR","Estoy a favor de la reforma política.","Eu estou a favor da reforma política."),
("pt-BR","es","Eu sou a favor da reforma política.",None),
("pt-BR","es","Como você me explica isso?","¿Cómo me explicas eso?"),
("es","pt-BR","En Brasil se habla portugués.",None),
("pt-BR","es","No Brasil se fala português.",None),
("es","pt-BR","El pronóstico para mañana es más lluvia.","A previsão para amanhã é mais chuva."),
("pt-BR","es","A previsão para amanhã é de mais chuva.","El pronóstico para mañana es de más lluvia."),
("pt-BR","es","Onde está o celular?","¿Dónde está el celular?"),
("pt-BR","es","Onde é o problema?","¿Dónde es el problema?"),
("es","pt-BR","¿Dónde estabas ayer?","Onde você estava ontem?"),
("pt-BR","es","Assine o contrato, por favor.","Firme el contrato, por favor."),
("es","pt-BR","Por favor, no haga ruido.","Por favor, não faça barulho."),
("pt-BR","es","Por favor, não faça barulho.","Por favor, no haga ruido."),
("es","pt-BR","Él es un huérfano de la guerra.","Ele é um órfão da guerra."),
("pt-BR","es","Ele é órfão de guerra.","Él es huérfano de guerra."),
("pt-BR","es","É outono, agora.","Es otoño ahora."),
("pt-BR","es","Eu fui, também.","Yo también fui."),
("es","pt-BR","Yo también fui.","Eu também fui."),
("pt-BR","es","Eu estarei de volta em uma hora.","Yo estaré de vuelta en una hora."),
("es","pt-BR","Estará de vuelta en diez minutos.","Estará de volta em dez minutos."),
("es","pt-BR","Ese es mi auto.","Esse é meu automóvel."),
("pt-BR","es","Esse é meu carro.","Ese es mi coche."),
("pt-BR","es","Esta é uma bela flor.","Esta es una bella flor."),
("es","pt-BR","Tengo dos hermanos y tres hermanas.","Eu tenho dois irmãos e três irmãs."),
("pt-BR","es","Tenho dois irmãos e três irmãs.","Yo tengo dos hermanos y tres hermanas."),
("es","pt-BR","Esos dos niños tenían la misma edad.","Esses dois meninos tinham a mesma idade."),
("es","pt-BR","Se me rompió el cristal del reloj.","O vidro do relógio quebrou."),
("pt-BR","es","O vidro do meu relógio quebrou.","Se rompió el cristal de mi reloj."),
("es","pt-BR","¡Qué lindo paisaje!","Que linda paisagem!"),
("pt-BR","es","Que linda paisagem!","¡Qué lindo paisaje!"),
("es","pt-BR","Es un muerto de hambre.","É um morto de fome."),
("pt-BR","es","É um morto de fome.","Es un muerto de hambre."),
("es","pt-BR","Siempre tengo hambre.","Eu sempre tenho fome."),
("pt-BR","es","Sempre estou com fome.","Yo siempre estoy con hambre."),
("es","pt-BR","¡Buenísimo!","Ótimo!"),
("pt-BR","es","Ótimo!","¡Buenísimo!"),
("es","pt-BR","La pausa para comer es de una hora.","A pausa para comer é de uma hora."),
("es","pt-BR","¿A qué hora llegas al trabajo?","A que horas você chega ao trabalho?"),
("pt-BR","es","A que horas você chega ao trabalho?","¿A qué hora llegas al trabajo?"),
("es","pt-BR","Hoy a la tarde iremos a la iglesia.","Hoje pela a tarde nós iremos para a igreja."),
("es","pt-BR","¿Qué piensas de la nueva película?","O que você pensa do novo filme?"),
("es","pt-BR","Ella llegó tarde a la escuela.","Ela chegou tarde à escola."),
("pt-BR","es","Ela chegou tarde à escola.","Ella llegó tarde a la escuela."),
("es","pt-BR","Fuimos a la playa a correr.","Nós fomos para a praia para correr."),
("pt-BR","es","Fomos à praia para correr.","Nosotros fuimos a la playa a correr."),
("es","pt-BR","Ellas hablan inglés y español.","Elas falam inglês e espanhol."),
("pt-BR","es","Elas falam inglês e espanhol.","Ellas hablan inglés y español."),
("es","pt-BR","No muy mal.","Não muito mal."),
("pt-BR","es","Não muito mal.","No muy mal."),
("es","pt-BR","¡Hablemos ruso!","Falemos russo!"),
("pt-BR","es","Falemos russo!","¡Hablemos ruso!"),
("pt-BR","es","Nós vamos sair à tarde.","Nosotros vamos a salir esta tarde."),
("pt-BR","es","Eu tenho de sair.","Yo tengo que salir."),
("es","pt-BR","Yo tengo que salir.","Eu tenho que sair."),
("es","pt-BR","No te entiendo.","Eu não te entendo."),
("pt-BR","es","Não te entendo.","Yo no te entiendo."),
("es","pt-BR","¿Me entiende?","Me entende?"),
("pt-BR","es","Você me entende?",None),
("es","pt-BR","Yo la conozco bien.","Eu a conheço bem."),
("pt-BR","es","Eu a conheço bem.","Yo la conozco bien."),
("es","pt-BR","¿Cómo está el libro?","Como o livro está?"),
("pt-BR","es","Como o livro está?",None),
("es","pt-BR","Hoy me comí una manzana.","Eu comi uma maçã hoje."),
("pt-BR","es","Hoje eu comi uma maçã.","Yo comí una manzana hoy."),
("es","pt-BR","Ella se está lavando las manos.","Ela se está lavando as mãos."),
("es","pt-BR","Ella me ama, y él a ella.","Ela me ama, e ele a ela."),
("pt-BR","es","Ela me ama, e ele a ela.","Ella me ama, y él a ella."),
("pt-BR","es","Ele ama a mim, e eu a ele.","Él ama a mí, y yo a él."),
("es","pt-BR","Él ama a mí, y yo a él.","Ele ama a mim, e eu a ele."),
("es","pt-BR","Él se cortó con el papel.","Ele se cortou com o papel."),
("pt-BR","es","Ele se cortou com o papel.","Él se cortó con el papel."),
("es","pt-BR","Es necesario que él estudie hoy.","É necessário que ele estude hoje."),
("pt-BR","es","É necessário que ele estude hoje.","Es necesario que él estudie hoy."),
("es","pt-BR","Es imposible que ella llegue tarde.","É impossível que ela chegue tarde."),
("es","pt-BR","Él llegó a ser médico.","Ele chegou a ser médico."),
("pt-BR","es","É impossível que ela chegue a ser professora.","Es imposible que ella llegue a ser profesora."),
("es","pt-BR","Es posible que nieve hoy.","É possível que neve hoje."),
("pt-BR","es","Pode ser que neve hoje.",None),
("es","pt-BR","Nevó por dos días.","Nevou por dois dias."),
("pt-BR","es","Nevou por dois dias.","Nevó por dos días."),
("es","pt-BR","Hoy había nevado.","Tinha nevado hoje."),
("pt-BR","es","Havia nevado.",None),
("es","pt-BR","Estaba empezando a nevar.","Estava começando a nevar."),
("pt-BR","es","Estava começando a nevar.","Estaba empezando a nevar."),
("es","pt-BR","Ella puede confiar en mí.","Ela pode confiar em mim."),
("es","pt-BR","Eso es todo lo que sé de él.","Isso é tudo que eu sei de ele."),
("pt-BR","es","Isso é tudo do que sei dele.","Eso es todo lo que yo sé de él."),
("es","pt-BR","No tienes que ir si no quieres.","Você não tem que ir se não quer."),
("pt-BR","es","Você não precisa ir se não quiser.","Tú no necesitas ir si no quiera."),
("es","pt-BR","Nevó muchos días.","Nevou muitos dias."),
("pt-BR","es","Ele morou na Ucrânia por muitos anos.",None),
("es","pt-BR","¿Es para él?","É para ele?"),
("pt-BR","es","É para ele?","¿Es para él?"),
("es","pt-BR","¡Ven a ver eso!","Venha para ver isso!"),
("pt-BR","es","Vem ver isso!",None),
("pt-BR","es","Você não precisa ir.","Tú no necesitas ir."),
("pt-BR","es","Hoje pela tarde nós iremos à igreja.","Hoy a tarde nosotros iremos a la iglesia."),
("pt-BR","es","A pausa para o almoço é de uma hora.","La pausa para el almuerzo es de una hora."),
("es","pt-BR","La puerta de la casa está cerrada, pero las ventanas están abiertas.","A porta da casa está fechada, mas as janelas estão abertas."),
("pt-BR","es","A porta da casa está fechada, mas as janelas estão abertas.","La puerta de la casa está cerrada, pero las ventanas están abiertas."),
("es","pt-BR","Está dormido.",None),
("es","pt-BR","A veces todo va mal.","Tudo às vezes vai mal."),
("pt-BR","es","Às vezes tudo dá errado.",None),
("es","pt-BR","Eso es lo que quiero saber.","Isso é o que eu quero saber."),
("pt-BR","es","É isso que eu quero saber.","Es lo que yo quiero saber."),
("es","pt-BR","Somos lo que pensamos.","Nós somos o que nós pensamos."),
("pt-BR","es","Somos o que pensamos.","Nosotros somos lo que nosotros pensamos."),
("es","pt-BR","Esto es todo lo que tengo.","Isto é tudo que eu tenho."),
("pt-BR","es","Isto é tudo o que eu quero.","Esto es todo que yo quiero."),
("es","pt-BR","Esto será una novedad para ellos.","Isto será uma novidade para eles."),
("pt-BR","es","Isto será uma novidade para eles.","Esto será una novedad para ellos."),
("pt-BR","es","Essas duas crianças tinham a mesma idade.","Esos dos niños tenían la misma edad."),
("es","pt-BR","Esta es mi revista científica preferida.","Esta é minha revista científica preferida."),
("pt-BR","es","Ele já está aqui.","Él ya está aquí."),
("es","pt-BR","Él ya está acá.",None),
("pt-BR","es","Esta é a minha revista científica preferida.","Esta es mi revista científica preferida."),
("es","pt-BR","¿Tiene esto en una talla más grande?","Tem isto em um tamanho maior?"),
("pt-BR","es","Tem em tamanho maior?","¿Tiene en talla más grande?"),
("es","pt-BR","El y yo somos profesores.","Ele e eu somos professores."),
("pt-BR","es","Eu e ele somos professores.","Yo y él somos profesores."),
("pt-BR","es","Como está?",None),
("es","pt-BR","¿Cómo está?",None),
("es","pt-BR","Habla del tema.",None),
("pt-BR","es","Eu gosto de gatos.","Me gustan gatos."),
("es","pt-BR","Me gustan los gatos.","Eu gosto dos gatos."),
("pt-BR","es","Eu conheço essas mulheres.","Yo conozco a esas mujeres."),
("es","pt-BR","Conozco a esas mujeres.","Eu conheço essas mulheres."),
("es","pt-BR","El autobús pasa a las siete.","O ônibus passa às sete."),
("pt-BR","es","O ônibus passa às sete horas.","El autobús pasa a las siete."),
("es","pt-BR","Llega a las ocho.",None),
("es","pt-BR","Él llega a las ocho.","Ele chega às oito."),
("pt-BR","es","Ele chega às oito.","Él llega a las ocho."),
("es","pt-BR","Él llevaba un abrigo azul.","Ele vestia um casaco azul."),
("pt-BR","es","Ele vestia um casaco azul.","Él llevaba un abrigo azul."),
("es","pt-BR","Quiero aprender.","Eu quero aprender."),
("pt-BR","es","Quero aprender.","Yo quiero aprender."),
("es","pt-BR","Soy un nuevo estudiante.","Eu sou um novo estudante."),
("pt-BR","es","Eu sou um estudante novo.","Yo soy un estudiante nuevo."),
("es","pt-BR","Son como yo.","São como eu."),
("pt-BR","es","São como eu.","Son como yo."),
("es","pt-BR","¿Podemos hablar de eso después?","Nós podemos falar sobre isso depois?"),
("pt-BR","es","Eu falo francês.","Yo hablo francés."),
("es","pt-BR","Yo hablo francés.","Eu falo francês."),
("es","pt-BR","Estudio portugués.","Eu estudo português."),
("pt-BR","es","Estudo português.","Yo estudio portugués."),
("es","pt-BR","Voy a estudiar alemán.","Eu vou estudar alemão."),
("pt-BR","es","Vou estudar alemão.","Yo voy a estudiar alemán."),
("es","pt-BR","Él quiere estudiar japonés.","Ele quer estudar japonês."),
("pt-BR","es","Ele quer estudar japonês.","Él quiere estudiar japonés."),
("pt-BR","es","Você chamou?","¿Tú llamaste?"),
# Medial frequency and additive operators under progressive aspect.
("es","pt-BR","Yo también estoy buscando trabajo.","Eu também estou procurando trabalho."),
("pt-BR","es","Eu também estou procurando trabalho.","Yo también estoy buscando trabajo."),
("es","pt-BR","Ella también está leyendo el libro.","Ela também está lendo o livro."),
("pt-BR","es","Ela também está lendo o livro.","Ella también está leyendo el libro."),
("es","pt-BR","Ella siempre está leyendo el libro.","Ela sempre está lendo o livro."),
("pt-BR","es","Ela sempre está lendo o livro.","Ella siempre está leyendo el libro."),
# Trailing phase operators after modal infinitives normalize to the
# preverbal medial position in both languages.
("es","pt-BR","No puedo morir todavía.","Eu ainda não posso morrer."),
("pt-BR","es","Não posso morrer ainda.","Yo todavía no puedo morir."),
("es","pt-BR","Ella puede leer el libro ya.","Ela já pode ler o livro."),
("es","pt-BR","Ella pudo morir todavía.",None),
# Lovely/asleep copular paradigms and mucho degree on comparatives.
("es","pt-BR","La mujer es bella.","A mulher é bela."),
("pt-BR","es","A mulher é bela.","La mujer es bella."),
("es","pt-BR","Ahora estoy mucho mejor.","Eu estou muito melhor agora."),
]
# The UD-attested hacer pair exists only in the direct pack.
if (a.pack/"dbnary-direct-evidence.json").exists():
 cases.append(("pt-BR","es","Ela faz isso.","Ella hace eso."))
cases.extend([
 ("es","pt-BR","Ella habla del proyecto.","Ela fala sobre o projeto."),
 ("pt-BR","es","Ela fala sobre o projeto.","Ella habla del proyecto."),
 ("es","pt-BR","Ella habla con los estudiantes.","Ela fala com os estudantes."),
 ("pt-BR","es","Ela fala com os estudantes.","Ella habla con los estudiantes."),
 ("es","pt-BR","Ella piensa en el contrato.","Ela pensa no contrato."),
 ("pt-BR","es","Ela pensa no contrato.","Ella piensa en el contrato."),
 ("es","pt-BR","Ella confía en la profesora.","Ela confia na professora."),
 ("pt-BR","es","Ela confia na professora.","Ella confía en la profesora."),
 ("es","pt-BR","Ella depende del contrato.","Ela depende do contrato."),
 ("pt-BR","es","Ela depende do contrato.","Ella depende del contrato."),
 ("es","pt-BR","Ella habla de el proyecto.",None),
 ("pt-BR","es","Ela pensa em o contrato.",None),
 ("es","pt-BR","Ella confía con la profesora.",None),
 ("pt-BR","es","Ela pensa no leite.",None),
 ("es","pt-BR","Ella tiene que leer el libro.","Ela tem que ler o livro."),
 ("pt-BR","es","Ela tem que ler o livro.","Ella tiene que leer el libro."),
 ("es","pt-BR","Ella dejó de leer el libro.","Ela deixou de ler o livro."),
 ("pt-BR","es","Ela deixou de ler o livro.","Ella dejó de leer el libro."),
 ("es","pt-BR","Ella acaba de leer el libro.","Ela acaba de ler o livro."),
 ("pt-BR","es","Ela acaba de ler o livro.","Ella acaba de leer el libro."),
 ("es","pt-BR","Ella sigue leyendo el libro.","Ela continua lendo o livro."),
 ("pt-BR","es","Ela continua lendo o livro.","Ella sigue leyendo el libro."),
 ("es","pt-BR","Ella tiene que leyendo el libro.",None),
 ("pt-BR","es","Ela continua ler o livro.",None),
 ("es","pt-BR","Ella tiene que confiar en la profesora.","Ela tem que confiar na professora."),
 ("pt-BR","es","Ela tem que confiar na professora.","Ella tiene que confiar en la profesora."),
 ("es","pt-BR","La estudiante que lee el libro trabaja.","A estudante que lê o livro trabalha."),
 ("pt-BR","es","A estudante que lê o livro trabalha.","La estudiante que lee el libro trabaja."),
 ("es","pt-BR","Las artistas que leen los libros trabajan.","As artistas que leem os livros trabalham."),
 ("pt-BR","es","As artistas que leem os livros trabalham.","Las artistas que leen los libros trabajan."),
 ("es","pt-BR","La periodista, que lee el libro, trabaja.","A jornalista, que lê o livro, trabalha."),
 ("pt-BR","es","A jornalista, que lê o livro, trabalha.","La periodista, que lee el libro, trabaja."),
 ("es","pt-BR","Las artistas que lee el libro trabajan.",None),
 ("pt-BR","es","A estudante que ela lê o livro trabalha.",None),
 ("es","pt-BR","La periodista, que lee el libro trabaja.",None),
 ("pt-BR","es","O livro que a jornalista lê abre.",None),
 ("es","pt-BR","El libro que ella lee es interesante.","O livro que ela lê é interessante."),
 ("pt-BR","es","O livro que ela lê é interessante.","El libro que ella lee es interesante."),
 ("es","pt-BR","Los libros que ella compra son interesantes.","Os livros que ela compra são interessantes."),
 ("pt-BR","es","Os livros que ela compra são interessantes.","Los libros que ella compra son interesantes."),
 ("es","pt-BR","El proyecto, que ella presenta, es importante.","O projeto, que ela apresenta, é importante."),
 ("pt-BR","es","O projeto, que ela apresenta, é importante.","El proyecto, que ella presenta, es importante."),
 ("es","pt-BR","El desayuno que ella abre es interesante.",None),
 ("pt-BR","es","O livro que ela lê o jornal é interessante.",None),
 ("es","pt-BR","El libro que ellas lee es interesante.",None),
 ("es","pt-BR","La familia es heterogénea.","A família é heterogênea."),
 ("pt-BR","es","A família é heterogênea.","La familia es heterogénea."),
 ("es","pt-BR","La importancia es relativa.","A importância é relativa."),
 ("pt-BR","es","A importância é relativa.","La importancia es relativa."),
 ("es","pt-BR","La familia está heterogénea.",None),
 ("es","pt-BR","Pep Guardiola lee el libro.","Pep Guardiola lê o livro."),
 ("pt-BR","es","Pep Guardiola lê o livro.","Pep Guardiola lee el libro."),
 ("es","pt-BR","Richard Gere habló del proyecto.","Richard Gere falou sobre o projeto."),
 ("pt-BR","es","Richard Gere falou sobre o projeto.","Richard Gere habló del proyecto."),
 ("es","pt-BR","Pep Guardiola leen el libro.",None),
 ("pt-BR","es","pep Guardiola lê o livro.",None),
])
cases.extend([
 ("es","pt-BR","Ella lee el libro; él trabaja.","Ela lê o livro; ele trabalha."),
 ("pt-BR","es","Ela lê o livro; ele trabalha.","Ella lee el libro; él trabaja."),
 ("es","pt-BR","La periodista trabaja: ella escribe una carta.","A jornalista trabalha: ela escreve uma carta."),
 ("pt-BR","es","A jornalista trabalha: ela escreve uma carta.","La periodista trabaja: ella escribe una carta."),
 ("es","pt-BR","Ella lee el libro; el contrato.",None),
 ("pt-BR","es","Ela lê o livro; ele trabalha: ela dorme.",None),
 ("es","pt-BR","Ella lee el libro; ¿él trabaja?",None),
 ("pt-BR","es","Ela trabalha às 10:00.",None),
])
cases.extend([
 ("es","pt-BR","El gobierno anuncia los resultados.","O governo anuncia os resultados."),
 ("pt-BR","es","O governo anuncia os resultados.","El gobierno anuncia los resultados."),
 ("es","pt-BR","La empresa financia el proyecto.","A empresa financia o projeto."),
 ("pt-BR","es","A empresa financia o projeto.","La empresa financia el proyecto."),
 ("es","pt-BR","El ministro confirma que ella trabaja.","O ministro confirma que ela trabalha."),
 ("pt-BR","es","O ministro confirma que ela trabalha.","El ministro confirma que ella trabaja."),
 ("es","pt-BR","El gobierno anuncia la leche.",None),
])
cases.extend([
 ("es","pt-BR","Yo no creo que ella lea el libro.","Eu não acredito que ela leia o livro."),
 ("pt-BR","es","Eu não acredito que ela leia o livro.","Yo no creo que ella lea el libro."),
 ("es","pt-BR","Ella no piensa que él compre el libro.","Ela não pensa que ele compre o livro."),
 ("pt-BR","es","Ela não pensa que ele compre o livro.","Ella no piensa que él compre el libro."),
 ("es","pt-BR","Yo no creo que ella lee el libro.",None),
 ("pt-BR","es","Não acredito que ela leia o livro.",None),
 ("es","pt-BR","Yo no sé que ella lea el libro.",None),
])
cases.extend([
 ("es","pt-BR","Ella envía la carta al profesor.","Ela envia a carta ao professor."),
 ("pt-BR","es","Ela envia a carta ao professor.","Ella envía la carta al profesor."),
 ("pt-BR","es","Ela envia a carta para o professor.","Ella envía la carta al profesor."),
 ("es","pt-BR","Ella muestra el libro a las estudiantes.","Ela mostra o livro às estudantes."),
 ("pt-BR","es","Ela mostra o livro às estudantes.","Ella muestra el libro a las estudiantes."),
 ("es","pt-BR","Ella entregó el documento al amigo.","Ela entregou o documento ao amigo."),
 ("pt-BR","es","Ela entregou o documento ao amigo.","Ella entregó el documento al amigo."),
 ("es","pt-BR","Ella envía la carta al libro.",None),
 ("pt-BR","es","Ela envia a carta à professor.",None),
 ("es","pt-BR","Ella lee el libro al profesor.",None),
])
cases.extend([
 ("es","pt-BR","Ella dijo: «Yo leo el libro».","Ela disse: «Eu leio o livro»."),
 ("pt-BR","es","Ela disse: «Eu leio o livro».","Ella dijo: «Yo leo el libro»."),
 ("es","pt-BR","Ella dice: “¿Tú lees el libro?”","Ela diz: “Você lê o livro?”"),
 ("pt-BR","es","Ela diz: “Você lê o livro?”","Ella dice: “¿Tú lees el libro?”"),
 ("es","pt-BR",'Ella dice: "Yo leo el libro."','Ela diz: "Eu leio o livro."'),
 ("es","pt-BR","Ella sabe: «Yo leo el libro».",None),
 ("pt-BR","es","Ela diz: «Eu leio o livro”.",None),
 ("es","pt-BR","Ella dice: «el contrato».",None),
 ("pt-BR","es","Ela diz: «Eu leio o livro»",None),
])
if (a.pack/"indicative-pro-drop.tsv").exists():
 cases.extend([
  ("es","pt-BR","Es interesante.","É interessante."),
  ("pt-BR","es","É interessante.","Es interesante."),
  ("es","pt-BR","Lee el libro.",None),
  ("pt-BR","es","Lê o livro.",None),
 ])
if (a.pack/"dbnary-direct-evidence.json").exists():
 cases.extend([
  ("es","pt-BR","La astronomía es interesante.","A astronomia é interessante."),
  ("pt-BR","es","A biogeografia é interessante.","La biogeografía es interesante."),
  ("es","pt-BR","El calcio es importante.","O cálcio é importante."),
  ("pt-BR","es","O colesterol é importante.","El colesterol es importante."),
  ("es","pt-BR","Ella come la almendra.","Ela come a amêndoa."),
  ("pt-BR","es","Ela usa a rampa.","Ella usa la rampa."),
  ("es","pt-BR","Ella compra la almendra.",None),
  ("pt-BR","es","Ela vê a rampa.",None),
  ("es","pt-BR","Hay una almendra.",None),
  ("es","pt-BR","Ella usa la harina.",None),
  ("es","pt-BR","Ella renueva el contrato.","Ela renova o contrato."),
  ("pt-BR","es","Ela renova o contrato.","Ella renueva el contrato."),
  ("es","pt-BR","Ella renueva el desayuno.",None),
  ("pt-BR","es","Ela renova o leite.",None),
  ("es","pt-BR","¿Qué renueva ella?",None),
 ])
cases.extend([
 ("es","pt-BR","Hay un libro en la biblioteca.","Há um livro na biblioteca."),
 ("pt-BR","es","Há um livro na biblioteca.","Hay un libro en la biblioteca."),
 ("es","pt-BR","No hay agua en la cocina.","Não há água na cozinha."),
 ("pt-BR","es","Não há água na cozinha.","No hay agua en la cocina."),
 ("es","pt-BR","Ella lee el libro en la biblioteca.","Ela lê o livro na biblioteca."),
 ("pt-BR","es","Ela lê o livro na biblioteca.","Ella lee el libro en la biblioteca."),
 ("es","pt-BR","¿Dónde está la profesora?","Onde a professora está?"),
 ("pt-BR","es","Onde a professora está?","¿Dónde está la profesora?"),
 ("es","pt-BR","¿Dónde está ella?","Onde ela está?"),
 ("pt-BR","es","Onde ela está?","¿Dónde está ella?"),
 ("es","pt-BR","¿Dónde está ella en la escuela?",None),
 ("pt-BR","es","Onde ela está na escola?",None),
 ("es","pt-BR","¿Dónde es la profesora?",None),
 ("pt-BR","es","Onde a professora é?",None),
 ("es","pt-BR","Hay un libro en la mesa.",None),
 ("pt-BR","es","Há um livro no biblioteca.",None),
 ("es","pt-BR","Ella lee el libro en el libro.",None),
 ("pt-BR","es","Ela lê o livro em a biblioteca.",None),
])
cases.extend([
 ("es","pt-BR","Ella escribe bien.","Ela escreve bem."),
 ("pt-BR","es","Ela escreve bem.","Ella escribe bien."),
 ("es","pt-BR","Ella lee el libro cuidadosamente.","Ela lê o livro cuidadosamente."),
 ("pt-BR","es","Ela lê o livro cuidadosamente.","Ella lee el libro cuidadosamente."),
 ("es","pt-BR","El profesor trabaja aquí.","O professor trabalha aqui."),
 ("pt-BR","es","O professor trabalha aqui.","El profesor trabaja aquí."),
 ("es","pt-BR","Ella está allí.","Ela está ali."),
 ("pt-BR","es","Ela está ali.","Ella está allí."),
 ("es","pt-BR","Ella llegó tarde.","Ela chegou tarde."),
 ("pt-BR","es","Ela chegou tarde.","Ella llegó tarde."),
 ("es","pt-BR","Ella es aquí.",None),
 ("pt-BR","es","Ela é aqui.",None),
 ("es","pt-BR","Ella trabaja aquí en la escuela.",None),
 ("pt-BR","es","Ela trabalha aqui na escola.",None),
 ("es","pt-BR","Ella quiere trabajar cuidadosamente.",None),
 ("pt-BR","es","Ela quer trabalhar cuidadosamente.",None),
])
cases.extend([
 ("es","pt-BR","Ella compra dos manzanas.","Ela compra duas maçãs."),
 ("pt-BR","es","Ela compra duas maçãs.","Ella compra dos manzanas."),
 ("es","pt-BR","Hay veintiún libros.","Há vinte e um livros."),
 ("pt-BR","es","Há vinte e um livros.","Hay veintiún libros."),
 ("es","pt-BR","Ella compra treinta y dos manzanas.","Ela compra trinta e duas maçãs."),
 ("pt-BR","es","Ela compra trinta e duas maçãs.","Ella compra treinta y dos manzanas."),
 ("es","pt-BR","Dos profesores trabajan.","Dois professores trabalham."),
 ("pt-BR","es","Dois professores trabalham.","Dos profesores trabajan."),
 ("es","pt-BR","Hay veintiuna cartas.","Há vinte e uma cartas."),
 ("pt-BR","es","Há vinte e uma cartas.","Hay veintiuna cartas."),
 ("es","pt-BR","Ella compra dos manzana.",None),
 ("pt-BR","es","Ela compra dois maçãs.",None),
 ("es","pt-BR","Hay veintiún cartas.",None),
 ("pt-BR","es","Há vinte e duas livros.",None),
 ("es","pt-BR","Ella compra treinta y manzanas.",None),
 ("pt-BR","es","Ela compra trinta e maçãs.",None),
])
cases.extend([
 ("es","pt-BR","Ella lee otros libros.","Ela lê outros livros."),
 ("pt-BR","es","Ela lê outros livros.","Ella lee otros libros."),
 ("es","pt-BR","Ella compra más manzanas.","Ela compra mais maçãs."),
 ("pt-BR","es","Ela compra mais maçãs.","Ella compra más manzanas."),
 ("es","pt-BR","Hay menos agua.","Há menos água."),
 ("pt-BR","es","Há menos água.","Hay menos agua."),
 ("es","pt-BR","Hay otras cartas.","Há outras cartas."),
 ("pt-BR","es","Há outras cartas.","Hay otras cartas."),
 ("es","pt-BR","Ella compra más libro.",None),
 ("pt-BR","es","Ela compra mais livro.",None),
 ("es","pt-BR","Ella compra otras libros.",None),
 ("pt-BR","es","Ela compra outros cartas.",None),
])
cases.extend([
 ("es","pt-BR","La leche fue comprada por la profesora.","O leite foi comprado pela professora."),
 ("pt-BR","es","O leite foi comprado pela professora.","La leche fue comprada por la profesora."),
 ("es","pt-BR","Las puertas fueron abiertas por los profesores.","As portas foram abertas pelos professores."),
 ("pt-BR","es","As portas foram abertas pelos professores.","Las puertas fueron abiertas por los profesores."),
 ("es","pt-BR","La leche será comprada por la profesora.","O leite será comprado pela professora."),
 ("pt-BR","es","O leite será comprado pela professora.","La leche será comprada por la profesora."),
 ("es","pt-BR","La leche fue comprada por un profesor.","O leite foi comprado por um professor."),
 ("pt-BR","es","O leite foi comprado por um professor.","La leche fue comprada por un profesor."),
 ("es","pt-BR","La leche fue comprado por la profesora.",None),
 ("pt-BR","es","O leite foi comprado pela professor.",None),
 ("es","pt-BR","La leche fue comprada por la carta.",None),
 ("pt-BR","es","O leite foi comprado por a professora.",None),
])
cases.extend([
 ("es","pt-BR","Ella compra el libro que él lee.","Ela compra o livro que ele lê."),
 ("pt-BR","es","Ela compra o livro que ele lê.","Ella compra el libro que él lee."),
 ("es","pt-BR","Ella compra un libro que él escribe.","Ela compra um livro que ele escreve."),
 ("pt-BR","es","Ela compra um livro que ele escreve.","Ella compra un libro que él escribe."),
 ("es","pt-BR","Ella ve a la periodista que trabaja.","Ela vê a jornalista que trabalha."),
 ("pt-BR","es","Ela vê a jornalista que trabalha.","Ella ve a la periodista que trabaja."),
 ("es","pt-BR","Ella compra el libro que él lee la carta.",None),
 ("pt-BR","es","Ela compra o livro que ele lê a carta.",None),
 ("es","pt-BR","Ella compra el libro que él trabajan.",None),
 ("pt-BR","es","Ela compra o livro que ele trabalham.",None),
 ("es","pt-BR","Ella compra el libro, que él lee.",None),
 ("pt-BR","es","Ela compra o livro, que ele lê.",None),
])
cases.extend([
 ("es","pt-BR","La población del país es grande.","A população do país é grande."),
 ("pt-BR","es","A população do país é grande.","La población del país es grande."),
 ("es","pt-BR","La economía de Canadá es importante.","A economia do Canadá é importante."),
 ("pt-BR","es","A economia do Canadá é importante.","La economía de Canadá es importante."),
 ("es","pt-BR","La puerta de la casa está abierta.","A porta da casa está aberta."),
 ("es","pt-BR","La puerta de la casa es pequeña.","A porta da casa é pequena."),
 ("pt-BR","es","A porta da casa é pequena.","La puerta de la casa es pequeña."),
 ("es","pt-BR","El resultado del proyecto es importante.","O resultado do projeto é importante."),
 ("pt-BR","es","O resultado do projeto é importante.","El resultado del proyecto es importante."),
 ("es","pt-BR","El resultado de la leche es importante.",None),
 ("pt-BR","es","O resultado do leite é importante.",None),
 ("pt-BR","es","A população de o país é grande.",None),
])
cases.extend([
 ("es","pt-BR","Ella ya compró el libro.","Ela já comprou o livro."),
 ("pt-BR","es","Ela já comprou o livro.","Ella ya compró el libro."),
 ("es","pt-BR","Ella todavía trabaja.","Ela ainda trabalha."),
 ("pt-BR","es","Ela ainda trabalha.","Ella todavía trabaja."),
 ("es","pt-BR","Ella todavía no lee el libro.","Ela ainda não lê o livro."),
 ("pt-BR","es","Ela ainda não lê o livro.","Ella todavía no lee el libro."),
 ("es","pt-BR","Ella ya no trabaja.","Ela já não trabalha."),
 ("pt-BR","es","Ela já não trabalha.","Ella ya no trabaja."),
 ("es","pt-BR","El profesor también lee el libro.","O professor também lê o livro."),
 ("pt-BR","es","O professor também lê o livro.","El profesor también lee el libro."),
 ("es","pt-BR","Ella también no lee el libro.",None),
 ("pt-BR","es","Ela também não lê o livro.",None),
 ("es","pt-BR","Ella ya quiere comprar el libro.","Ela já quer comprar o livro."),
 ("pt-BR","es","Ela já quer comprar o livro.","Ella ya quiere comprar el libro."),
 ("es","pt-BR","Ella todavía compró el libro.",None),
 ("pt-BR","es","Ela ainda comprou o livro.",None),
])
cases.extend([
 ("es","pt-BR","Ella trabaja para comprar el libro.","Ela trabalha para comprar o livro."),
 ("pt-BR","es","Ela trabalha para comprar o livro.","Ella trabaja para comprar el libro."),
 ("es","pt-BR","El profesor viaja para estudiar.","O professor viaja para estudar."),
 ("pt-BR","es","O professor viaja para estudar.","El profesor viaja para estudiar."),
 ("es","pt-BR","Ella vende el coche para comprar una casa.","Ela vende o carro para comprar uma casa."),
 ("pt-BR","es","Ela vende o carro para comprar uma casa.","Ella vende el coche para comprar una casa."),
 ("es","pt-BR","Ella trabaja para no perder la llave.","Ela trabalha para não perder a chave."),
 ("pt-BR","es","Ela trabalha para não perder a chave.","Ella trabaja para no perder la llave."),
 ("es","pt-BR","Ella trabaja para él compra el libro.",None),
 ("pt-BR","es","Ela trabalha para ele compra o livro.",None),
 ("es","pt-BR","Ella compra el libro para leer.",None),
 ("pt-BR","es","Ela compra o livro para ler.",None),
 ("es","pt-BR","Ella trabaja para compran el libro.",None),
 ("pt-BR","es","Ela trabalha para compram o livro.",None),
])
ud_nominal_file=a.pack/"ud-nominal-cell-evidence.json"
if ud_nominal_file.exists():
 data=json.loads(ud_nominal_file.read_text(encoding="utf-8"))
 available={tuple(line.split("\t")) for line in (a.pack/"forms.tsv").read_text(encoding="utf-8").splitlines()}
 for record in data["cells"]:
  assert len(set(record["sources"]))==2
  assert (record["language"],record["sense"],record["pos"],"-",record["number"],record["gender"],"-",record["surface"]) in available
 for record in data["mappings"]:
  assert record["shared_synsets"]==record["target_documented_synsets"] and record["shared_synsets"]
 print("UD_NOMINAL_MORPHOLOGY_EVIDENCE",len(data["cells"]),len(data["mappings"]))
scoped_adv_file=a.pack/"scoped-adverb-evidence.json"
if scoped_adv_file.exists():
 records=json.loads(scoped_adv_file.read_text(encoding="utf-8"))
 forms={};verb_surfaces={}
 for line in (a.pack/"forms.tsv").read_text(encoding="utf-8").splitlines():
  l,i,p,person,n,g,tense,surface=line.split("\t")
  forms.setdefault((l,i,p,person,n,g,tense),set()).add(surface)
  if p.startswith("v"):verb_surfaces.setdefault((l,surface),set()).add(i)
 counts={}
 for r in records:
  sl,adv,src,tgt=r["row"];tl="pt-BR" if sl=="es" else "es"
  assert r["shared_synsets"] and r["source_corpora"] and r["target_corpora"]
  if counts.get(sl,0)>=5:continue
  sc=forms.get((sl,src,"vi","1","sg","-","present"),set())
  tc=forms.get((tl,tgt,"vi","1","sg","-","present"),set())
  if len(sc)!=1 or len(tc)!=1:continue
  v=next(iter(sc));tv=next(iter(tc))
  if len(verb_surfaces[sl,v])!=1:continue
  pron="Yo" if sl=="es" else "Eu";target_pron="Yo" if tl=="es" else "Eu"
  cases.append((sl,tl,pron+" "+v+" "+r["source_adverb"]+".",target_pron+" "+tv+" "+r["target_adverb"]+"."))
  counts[sl]=counts.get(sl,0)+1
 print("SCOPED_ADVERB_FRAMES",len(records),counts)
human_file=a.pack/"qualified-human-role-evidence.json"
if human_file.exists():
 records=json.loads(human_file.read_text(encoding="utf-8"))
 nouns={};readings={}
 for line in (a.pack/"forms.tsv").read_text(encoding="utf-8").splitlines():
  l,i,p,person,n,g,tense,surface=line.split("\t")
  if p=="noun" and n=="sg":
   nouns.setdefault((l,i),set()).add((g,surface))
   readings.setdefault((l,surface),set()).add(i)
 counts={}
 for ev in records:
  sl=ev["source_language"];tl="pt-BR" if sl=="es" else "es"
  if counts.get(sl,0)>=6:continue
  sc=nouns.get((sl,ev["source_id"]),set());tc=nouns.get((tl,ev["target_id"]),set())
  if len(sc)!=1 or len(tc)!=1:continue
  g,surface=next(iter(sc));tg,target=next(iter(tc))
  if g!=tg or len(readings[sl,surface])!=1:continue
  article=lambda l,g:("un" if g=="m" else "una") if l=="es" else ("um" if g=="m" else "uma")
  existential=lambda l:"Hay" if l=="es" else "Há"
  cases.append((sl,tl,existential(sl)+" "+article(sl,g)+" "+surface+".",existential(tl)+" "+article(tl,tg)+" "+target+"."))
  cases.append((sl,tl,existential(sl)+" "+article(sl,"f" if g=="m" else "m")+" "+surface+".",None))
  counts[sl]=counts.get(sl,0)+1
 print("QUALIFIED_HUMAN_ROLE_REGRESSION_RECORDS",len(records),counts)
cross_dictionary_file=a.pack/"cross-dictionary-evidence.json"
if cross_dictionary_file.exists():
 records=json.loads(cross_dictionary_file.read_text(encoding="utf-8"))
 for record in records:
  assert record["direct_corroboration"]["source_senses"] and record["panlex_entry_witnesses"]
  ss=set(record["source_documented_synsets"]);ts=set(record["target_documented_synsets"])
  assert (ss or ts) and (not ss or not ts or ss<=ts)
 print("CROSS_DICTIONARY_COMPLETE_SENSE_RECORDS",len(records))
cases.extend([
 ("es","pt-BR","Ella trabajó durante 1,5 horas.","Ela trabalhou durante 1,5 horas."),
 ("pt-BR","es","Ela trabalhou durante 1,5 horas.","Ella trabajó durante 1,5 horas."),
 ("es","pt-BR","Hay 1.000.000 personas.","Há 1.000.000 pessoas."),
 ("pt-BR","es","Há 1.000.000 pessoas.","Hay 1.000.000 personas."),
 ("es","pt-BR","Hay 1000000 personas.","Há 1000000 pessoas."),
 ("pt-BR","es","Há 1000000 pessoas.","Hay 1000000 personas."),
 ("es","pt-BR","Hay 1.000 personas.",None),
 ("pt-BR","es","Há 1.000 pessoas.",None),
 ("es","pt-BR","Ella compra 1,5 libros.",None),
 ("pt-BR","es","Ela compra 1,5 livros.",None),
 ("es","pt-BR","Ella trabajó durante 1,500 horas.",None),
 ("pt-BR","es","Ela trabalhou durante 1,500 horas.",None),
 ("es","pt-BR","Hay 1.00.000 personas.",None),
 ("pt-BR","es","Há 1.00.000 pessoas.",None),
])
cases.extend([
 ("es","pt-BR","Ella compra el primer libro.","Ela compra o primeiro livro."),
 ("pt-BR","es","Ela compra o primeiro livro.","Ella compra el primer libro."),
 ("es","pt-BR","Ella lee la tercera carta.","Ela lê a terceira carta."),
 ("pt-BR","es","Ela lê a terceira carta.","Ella lee la tercera carta."),
 ("es","pt-BR","Ella compra una gran casa.","Ela compra uma grande casa."),
 ("pt-BR","es","Ela compra uma grande casa.","Ella compra una gran casa."),
 ("es","pt-BR","Ella lee el mismo libro.","Ela lê o mesmo livro."),
 ("pt-BR","es","Ela lê o mesmo livro.","Ella lee el mismo libro."),
 ("es","pt-BR","Ella trabaja en la primera escuela.","Ela trabalha na primeira escola."),
 ("pt-BR","es","Ela trabalha na primeira escola.","Ella trabaja en la primera escuela."),
 ("es","pt-BR","Ella lee el primer libro nuevo.","Ela lê o primeiro livro novo."),
 ("pt-BR","es","Ela lê o primeiro livro novo.","Ella lee el primer libro nuevo."),
 ("es","pt-BR","Ella lee la primer carta.",None),
 ("pt-BR","es","Ela lê a primeiro carta.",None),
 ("es","pt-BR","Ella compra una mismo casa.",None),
 ("pt-BR","es","Ela compra uma mesmo casa.",None),
])
cases.extend([
 ("es","pt-BR","Nadie trabaja.","Ninguém trabalha."),
 ("pt-BR","es","Ninguém trabalha.","Nadie trabaja."),
 ("es","pt-BR","Alguien lee el libro.","Alguém lê o livro."),
 ("pt-BR","es","Alguém lê o livro.","Alguien lee el libro."),
 ("es","pt-BR","Ella no ve a nadie.","Ela não vê ninguém."),
 ("pt-BR","es","Ela não vê ninguém.","Ella no ve a nadie."),
 ("es","pt-BR","Ella compra algo.","Ela compra algo."),
 ("pt-BR","es","Ela compra algo.","Ella compra algo."),
 ("es","pt-BR","Ella no lee nada.","Ela não lê nada."),
 ("pt-BR","es","Ela não lê nada.","Ella no lee nada."),
 ("es","pt-BR","Ella lee todo.","Ela lê tudo."),
 ("pt-BR","es","Ela lê tudo.","Ella lee todo."),
 ("es","pt-BR","Hay alguien.","Há alguém."),
 ("pt-BR","es","Há alguém.","Hay alguien."),
 ("es","pt-BR","No hay nada.","Não há nada."),
 ("pt-BR","es","Não há nada.","No hay nada."),
 ("es","pt-BR","Ella ve a alguien.","Ela vê alguém."),
 ("pt-BR","es","Ela vê alguém.","Ella ve a alguien."),
 ("es","pt-BR","Ella ve nadie.",None),
 ("pt-BR","es","Ela vê ninguém.",None),
 ("es","pt-BR","Ella lee a algo.",None),
 ("pt-BR","es","Ela lê a algo.",None),
 ("es","pt-BR","Nadie no trabaja.",None),
 ("pt-BR","es","Ninguém não trabalha.",None),
 ("es","pt-BR","Algo trabaja.",None),
 ("pt-BR","es","Algo trabalha.",None),
 ("es","pt-BR","Ella no compra algo.",None),
 ("pt-BR","es","Ela não compra algo.",None),
])
cases.extend([
 ("es","pt-BR","Cuando ella trabaja, él afirma que yo no duermo.","Quando ela trabalha, ele afirma que eu não durmo."),
 ("pt-BR","es","Quando ela trabalha, ele afirma que eu não durmo.","Cuando ella trabaja, él afirma que yo no duermo."),
 ("es","pt-BR","Si ella trabaja, él afirma que yo no duermo.","Se ela trabalha, ele afirma que eu não durmo."),
 ("pt-BR","es","Se ela trabalha, ele afirma que eu não durmo.","Si ella trabaja, él afirma que yo no duermo."),
 ("es","pt-BR","Ella quiere que yo lea el libro y él escriba una carta.","Ela quer que eu leia o livro e ele escreva uma carta."),
 ("pt-BR","es","Ela quer que eu leia o livro e ele escreva uma carta.","Ella quiere que yo lea el libro y él escriba una carta."),
 ("es","pt-BR","Ella quiere que yo lea el libro o él escriba una carta.","Ela quer que eu leia o livro ou ele escreva uma carta."),
 ("pt-BR","es","Ela quer que eu leia o livro ou ele escreva uma carta.","Ella quiere que yo lea el libro o él escriba una carta."),
 ("es","pt-BR","Ella afirma que yo duermo y él trabaja.",None),
 ("pt-BR","es","Ela afirma que eu durmo e ele trabalha.",None),
 ("es","pt-BR","Ella afirma que yo duermo cuando él trabaja.",None),
 ("pt-BR","es","Ela afirma que eu durmo quando ele trabalha.",None),
 ("es","pt-BR","Cuando ella trabaja, él afirma que yo no dormimos.",None),
 ("pt-BR","es","Quando ela trabalha, ele afirma que eu não dormimos.",None),
])
cases.extend([
 ("es","pt-BR","Ella trabaja antes de la reunión.","Ela trabalha antes da reunião."),
 ("pt-BR","es","Ela trabalha antes da reunião.","Ella trabaja antes de la reunión."),
 ("es","pt-BR","Ella trabaja después del invierno.","Ela trabalha depois do inverno."),
 ("pt-BR","es","Ela trabalha depois do inverno.","Ella trabaja después del invierno."),
 ("pt-BR","es","Ela trabalha após a reunião.","Ella trabaja después de la reunión."),
 ("es","pt-BR","Después de la reunión, ella lee el libro.","Depois da reunião, ela lê o livro."),
 ("pt-BR","es","Depois da reunião, ela lê o livro.","Después de la reunión, ella lee el libro."),
 ("es","pt-BR","Ella trabaja desde el invierno.","Ela trabalha desde o inverno."),
 ("pt-BR","es","Ela trabalha desde o inverno.","Ella trabaja desde el invierno."),
 ("es","pt-BR","Ella trabajó desde el invierno.",None),
 ("pt-BR","es","Ela trabalhou desde o inverno.",None),
 ("es","pt-BR","Ella trabaja antes del libro.",None),
 ("pt-BR","es","Ela trabalha antes do livro.",None),
 ("es","pt-BR","Ella trabaja antes de el invierno.",None),
 ("pt-BR","es","Ela trabalha antes de a reunião.",None),
])
cases.extend([
 ("es","pt-BR","El libro está debajo de la mesa.","O livro está embaixo da mesa."),
 ("pt-BR","es","O livro está embaixo da mesa.","El libro está debajo de la mesa."),
 ("es","pt-BR","La llave está dentro de la caja.","A chave está dentro da caixa."),
 ("pt-BR","es","A chave está dentro da caixa.","La llave está dentro de la caja."),
 ("es","pt-BR","Ella vive cerca del hospital.","Ela vive perto do hospital."),
 ("pt-BR","es","Ela vive perto do hospital.","Ella vive cerca del hospital."),
 ("es","pt-BR","Hay un libro sobre la mesa.","Há um livro sobre a mesa."),
 ("pt-BR","es","Há um livro sobre a mesa.","Hay un libro sobre la mesa."),
 ("es","pt-BR","La llave está entre la caja y el libro.","A chave está entre a caixa e o livro."),
 ("pt-BR","es","A chave está entre a caixa e o livro.","La llave está entre la caja y el libro."),
 ("es","pt-BR","El libro está fuera de la caja.","O livro está fora da caixa."),
 ("pt-BR","es","O livro está fora da caixa.","El libro está fuera de la caja."),
 ("es","pt-BR","La idea está debajo de la mesa.",None),
 ("pt-BR","es","A ideia está embaixo da mesa.",None),
 ("es","pt-BR","El libro está debajo del libro y la caja.",None),
 ("pt-BR","es","O livro está embaixo do livro e a caixa.",None),
 ("es","pt-BR","El libro está cerca de el hospital.",None),
 ("pt-BR","es","O livro está perto de o hospital.",None),
 ("es","pt-BR","El libro está entre la mesa y la mesa.",None),
 ("pt-BR","es","O livro está entre a mesa e a mesa.",None),
])
# Alias regression: generate a bounded structural check only from
# independently attested noun feature cells with unique lexical IDs.
alias_file=a.pack/"lexical-alias-evidence.json"
if alias_file.exists():
 records=json.loads(alias_file.read_text(encoding="utf-8"))
 nouns={};readings={}
 for line in (a.pack/"forms.tsv").read_text(encoding="utf-8").splitlines():
  l,i,p,person,n,g,tense,surface=line.split("\t")
  if p=="noun" and n=="sg":
   nouns.setdefault((l,i),set()).add((g,surface))
   readings.setdefault((l,surface),set()).add(i)
 counts={}
 for record in records:
  sl=record["source_language"];tl="pt-BR" if sl=="es" else "es"
  if counts.get(sl,0)>=6:continue
  src,tgt=record["source_id"],record["target_id"]
  sc=nouns.get((sl,src),set());tc=nouns.get((tl,tgt),set())
  if len(sc)!=1 or len(tc)!=1:continue
  sg,surface=next(iter(sc));tg,target=next(iter(tc))
  if len(readings[sl,surface])!=1:continue
  article=lambda lang,gender:("La" if gender=="f" else "El") if lang=="es" else ("A" if gender=="f" else "O")
  # The invariant adjective important exercises target noun identity
  # and gender transfer without depending on a frozen sentence.
  source=article(sl,sg)+" "+surface+(" es importante." if sl=="es" else " é importante.")
  expected=article(tl,tg)+" "+target+(" es importante." if tl=="es" else " é importante.")
  cases.append((sl,tl,source,expected));counts[sl]=counts.get(sl,0)+1
 print("LEXICAL_ALIAS_REGRESSION_RECORDS",len(records),counts)
animal_file=a.pack/"animal-kind-evidence.json"
if animal_file.exists():
 records=json.loads(animal_file.read_text(encoding="utf-8"))
 nouns={};readings={}
 for line in (a.pack/"forms.tsv").read_text(encoding="utf-8").splitlines():
  l,i,p,person,n,g,tense,surface=line.split("\t")
  if p=="noun" and n=="sg":
   nouns.setdefault((l,i),set()).add((g,surface))
   readings.setdefault((l,surface),set()).add(i)
 counts={}
 for record in records:
  sl=record["source_language"];tl="pt-BR" if sl=="es" else "es"
  if counts.get(sl,0)>=6:continue
  sc=nouns.get((sl,record["source_id"]),set());tc=nouns.get((tl,record["target_id"]),set())
  if len(sc)!=1 or len(tc)!=1:continue
  sg,surface=next(iter(sc));tg,target=next(iter(tc))
  if len(readings[sl,surface])!=1:continue
  article=lambda lang,gender:("la" if gender=="f" else "el") if lang=="es" else ("a" if gender=="f" else "o")
  source=article(sl,sg).capitalize()+" "+surface+(" es grande." if sl=="es" else " é grande.")
  expected=article(tl,tg).capitalize()+" "+target+(" es grande." if tl=="es" else " é grande.")
  cases.append((sl,tl,source,expected))
  cases.append((sl,tl,("Ella ve " if sl=="es" else "Ela vê ")+article(sl,sg)+" "+surface+".",None))
  counts[sl]=counts.get(sl,0)+1
 print("ANIMAL_KIND_REGRESSION_RECORDS",len(records),counts)
# Every frame-scoped nominal has an independently witnessed predicate.
# Verify the restricted reading cannot leak into an existential, and
# use unique attested feature cells for positive bidirectional cases.
scoped=a.pack/"scoped-object-evidence.json"
if scoped.exists():
 scope_records=json.loads(scoped.read_text(encoding="utf-8"))
 cells={};surface_ids={}
 for line in (a.pack/"forms.tsv").read_text(encoding="utf-8").splitlines():
  l,i,p,person,n,g,tense,surface=line.split("\t")
  cells.setdefault((l,i,p,person,n,g,tense),set()).add(surface)
  surface_ids.setdefault((l,p,surface),set()).add(i)
 counts={}
 for record in scope_records:
  sl,src,verb,tgt,target_verb=record["row"]
  tl="pt-BR" if sl=="es" else "es"
  if counts.get(sl,0)>=8:continue
  noun_cells=[(g,next(iter(v))) for (l,i,p,person,n,g,tense),v in cells.items()
              if (l,i,p,person,n,tense)==(sl,src,"noun","-","sg","-") and len(v)==1]
  target_cells=[(g,next(iter(v))) for (l,i,p,person,n,g,tense),v in cells.items()
                if (l,i,p,person,n,tense)==(tl,tgt,"noun","-","sg","-") and len(v)==1]
  if len(noun_cells)!=1 or len(target_cells)!=1:continue
  g,noun=noun_cells[0];tg,tnoun=target_cells[0]
  article=lambda lang,gender:("una" if gender=="f" else "un") if lang=="es" else ("uma" if gender=="f" else "um")
  # A scoped form cannot be promoted to a free-standing nominal.
  cases.append((sl,tl,("Hay" if sl=="es" else "Há")+" "+article(sl,g)+" "+noun+".",None))
  sv=cells.get((sl,verb,"vt","1","sg","-","present"),set())
  tv=cells.get((tl,target_verb,"vt","1","sg","-","present"),set())
  if len(sv)==len(tv)==1 and len(surface_ids.get((sl,"vt",next(iter(sv))),set()))==1:
   src_text=("Yo" if sl=="es" else "Eu")+" "+next(iter(sv))+" "+article(sl,g)+" "+noun+"."
   tgt_text=("Yo" if tl=="es" else "Eu")+" "+next(iter(tv))+" "+article(tl,tg)+" "+tnoun+"."
   cases.append((sl,tl,src_text,tgt_text))
  counts[sl]=counts.get(sl,0)+1
 print("SCOPED_OBJECT_REGRESSION_FRAMES",len(scope_records),counts)
# Exercise the real, newly compiled contextual lattice independently
# of the frozen corpus. An existential pivot supplies no class evidence,
# so multiple class readings must survive and produce an abstention.
provenance=a.pack/"provenance.json"
context_cases=set()
if provenance.exists():
 data=json.loads(provenance.read_text(encoding="utf-8"))
 groups={}
 for record in data.get("sense_evidence",[]):
  if "context_class" in record:
   key=(record["source_language"],record["source_lemma"])
   groups.setdefault(key,[]).append(record)
 noun_forms={}
 for line in (a.pack/"forms.tsv").read_text(encoding="utf-8").splitlines():
  l,s,p,person,n,g,tense,surface=line.split("\t")
  if p=="noun" and n=="sg":noun_forms[l,s]=(surface,g)
 counts={}
 for (sl,lemma),records in sorted(groups.items()):
  assert len(records)>=2
  assert len({r["context_class"] for r in records})==len(records)
  assert set().union(*(set(r["shared_synsets"]) for r in records))==set(records[0]["complete_source_synsets"])
  if counts.get(sl,0)>=5:continue
  surface,g=noun_forms[sl,records[0]["source_id"]]
  tl="pt-BR" if sl=="es" else "es"
  article=("una" if g=="f" else "un") if sl=="es" else ("uma" if g=="f" else "um")
  src=("Hay" if sl=="es" else "Há")+" "+article+" "+surface+"."
  cases.append((sl,tl,src,None));context_cases.add((sl,src))
  counts[sl]=counts.get(sl,0)+1
 print("CONTEXTUAL_LATTICE_REGRESSION_GROUPS",len(groups),counts)
if provenance.exists():
 records=[r for r in data.get("sense_evidence",[]) if r.get("abstract_context") and "scoped_context_class" in r]
 # A source noun may have other unrestricted identities; check only
 # those whose actual singular surface has no independent unscoped reading.
 source_ids={}
 for line in (a.pack/"forms.tsv").read_text(encoding="utf-8").splitlines():
  l,i,p,person,n,g,tense,surface=line.split("\t")
  if p=="noun" and n=="sg":source_ids.setdefault((l,surface),set()).add(i)
 scoped_ids={(r["source_language"],r["source_id"]) for r in records}
 counts={}
 for record in records:
  sl=record["source_language"];tl="pt-BR" if sl=="es" else "es"
  if counts.get(sl,0)>=8:continue
  cell=noun_forms.get((sl,record["source_id"]))
  if not cell:continue
  surface,g=cell
  if not all((sl,i) in scoped_ids for i in source_ids.get((sl,surface),set())):continue
  article=("una" if g=="f" else "un") if sl=="es" else ("uma" if g=="f" else "um")
  cases.append((sl,tl,("Hay" if sl=="es" else "Há")+" "+article+" "+surface+".",None))
  counts[sl]=counts.get(sl,0)+1
 print("ABSTRACT_SCOPED_NOMINAL_REGRESSION_RECORDS",len(records),counts)
# Written integer composition: independent grammatical fixtures.
if (a.pack/"written-large-cardinals.tsv").exists():
 cases.extend([
  ("es","pt-BR","Hay cien libros.","Há cem livros."),
  ("pt-BR","es","Há cento e um livros.","Hay ciento un libros."),
  ("es","pt-BR","Hay doscientas personas.","Há duzentas pessoas."),
  ("pt-BR","es","Há trezentas e vinte pessoas.","Hay trescientas veinte personas."),
  ("es","pt-BR","Hay mil libros.","Há mil livros."),
  ("es","pt-BR","Hay dos mil personas.","Há duas mil pessoas."),
  ("pt-BR","es","Há duas mil e cem pessoas.","Hay dos mil cien personas."),
  ("es","pt-BR","Hay mil doscientos treinta libros.","Há mil duzentos e trinta livros."),
  ("es","pt-BR","Hay ciento libros.",None),
  ("pt-BR","es","Há cem e um livros.",None),
  ("es","pt-BR","Hay doscientos personas.",None),
  ("pt-BR","es","Há duzentos pessoas.",None),
  ("es","pt-BR","Hay un mil libros.",None),
 ])
# Compositional regressions, independent of the locked corpora.
# Modal/passive and comparative numeric operators preserve the patient,
# modal tense, grammatical gender and strict inequality respectively.
if (a.pack/"composed-passives.tsv").exists():
 cases.extend([
  ("es","pt-BR","La leche puede ser comprada.","O leite pode ser comprado."),
  ("pt-BR","es","O leite pode ser comprado.","La leche puede ser comprada."),
  ("es","pt-BR","La leche no puede ser comprada por la profesora.","O leite não pode ser comprado pela professora."),
  ("pt-BR","es","O leite não pode ser comprado pela professora.","La leche no puede ser comprada por la profesora."),
  ("es","pt-BR","La leche puede ser comprado.",None),
  ("pt-BR","es","O leite pode ser comprada.",None),
  ("es","pt-BR","La leche puede ser comprada por la carta.",None),
  ("pt-BR","es","O leite pode ser comprado pela carta.",None),
 ])
if (a.pack/"threshold-quantities.tsv").exists():
 cases.extend([
  ("es","pt-BR","Hay más de 3 libros.","Há mais de 3 livros."),
  ("pt-BR","es","Há mais de 3 livros.","Hay más de 3 libros."),
  ("es","pt-BR","Hay menos de veinte cartas.","Há menos de vinte cartas."),
  ("pt-BR","es","Há menos de vinte cartas.","Hay menos de veinte cartas."),
  ("es","pt-BR","Ella compra más de tres libros.","Ela compra mais de três livros."),
  ("pt-BR","es","Ela compra mais de três livros.","Ella compra más de tres libros."),
  ("es","pt-BR","Hay más de 3 libro.",None),
  ("pt-BR","es","Há mais de três livro.",None),
 ])
if (a.pack/"multiword-linkage.tsv").exists():
 cases.extend([
  ("es","pt-BR","Ella lee el libro ya que él trabaja.","Ela lê o livro já que ele trabalha."),
  ("pt-BR","es","Ela lê o livro já que ele trabalha.","Ella lee el libro ya que él trabaja."),
  ("es","pt-BR","Dado que ella trabaja, él lee.","Dado que ela trabalha, ele lê."),
  ("pt-BR","es","Dado que ela trabalha, ele lê.","Dado que ella trabaja, él lee."),
  ("es","pt-BR","Aunque ella trabaje, él lee.","Ainda que ela trabalhe, ele lê."),
  ("pt-BR","es","Ainda que ela trabalhe, ele lê.","Aunque ella trabaje, él lee."),
  ("es","pt-BR","Ella lee aunque él trabaje.","Ela lê ainda que ele trabalhe."),
  ("pt-BR","es","Ela lê ainda que ele trabalhe.","Ella lee aunque él trabaje."),
  ("es","pt-BR","Aunque ella trabaja, él lee.",None),
  ("pt-BR","es","Ainda que ela trabalha, ele lê.",None),
  ("es","pt-BR","Ella lee y él trabaja ya que yo duermo.",None),
  ("pt-BR","es","Ela lê e ele trabalha já que eu durmo.",None),
 ])
if (a.pack/"postposed-subjects.tsv").exists():
 cases.extend([
  ("es","pt-BR","Existen problemas.","Existem problemas."),
  ("pt-BR","es","Existem problemas.","Existen problemas."),
  ("es","pt-BR","No existen problemas.","Não existem problemas."),
  ("pt-BR","es","Não existem problemas.","No existen problemas."),
  ("es","pt-BR","Llegaron los niños.","Chegaram os meninos."),
  ("pt-BR","es","Chegaram os meninos.","Llegaron los niños."),
  ("es","pt-BR","Llegó el tren a la estación.","Chegou o trem à estação."),
  ("pt-BR","es","Chegou o trem à estação.","Llegó el tren a la estación."),
  ("es","pt-BR","Hay una estación.",None),
  ("pt-BR","es","Há uma estação.",None),
  ("es","pt-BR","Existen un problema.",None),
  ("pt-BR","es","Existem um problema.",None),
  ("es","pt-BR","Llegó los niños.",None),
  ("pt-BR","es","Chegou os meninos.",None),
 ])
# Generate independent lexical combination tests from attested frames;
# use only uniquely realized singular noun/adjective identities and
# exclude fixed prenominal homographs so the expected parse is unique.
pre_path=a.pack/"prenominal-lexical-evidence.json"
if pre_path.exists():
 records=json.loads(pre_path.read_text(encoding="utf-8"))
 cells={};surfaces={}
 for line in (a.pack/"forms.tsv").read_text(encoding="utf-8").splitlines():
  l,i,p,person,n,g,tense,surface=line.split("\t")
  if p not in ("noun","adj") or n!="sg":continue
  cells.setdefault((l,i,p,g),set()).add(surface)
  surfaces.setdefault((l,p,surface),set()).add(i)
 counts={}
 for record in records:
  sl,ns,ad,nt,adt=record["row"];tl="pt-BR" if sl=="es" else "es"
  if counts.get(sl,0)>=8:continue
  forms=[]
  for l,n,a_id in ((sl,ns,ad),(tl,nt,adt)):
   nouns=[(g,next(iter(v))) for g in ("m","f") if len(v:=cells.get((l,n,"noun",g),set()))==1]
   if len(nouns)!=1:break
   g,noun=nouns[0];adj=cells.get((l,a_id,"adj",g),set())
   if len(adj)!=1:break
   adj=next(iter(adj))
   if len(surfaces.get((l,"noun",noun),set()))!=1 or len(surfaces.get((l,"adj",adj),set()))!=1:break
   article=("una" if g=="f" else "un") if l=="es" else ("uma" if g=="f" else "um")
   forms.append(("Hay" if l=="es" else "Há")+" "+article+" "+adj+" "+noun+".")
  if len(forms)!=2:continue
  cases.append((sl,tl,*forms));counts[sl]=counts.get(sl,0)+1
 print("ATTESTED_PRENOMINAL_LEXICAL_COMBINATIONS",len(records),counts)
role_path=a.pack/"directional-role-graph-evidence.json"
if role_path.exists():
 records=json.loads(role_path.read_text(encoding="utf-8"))
 cells={};readings={};pos_by_id={}
 for line in (a.pack/"forms.tsv").read_text(encoding="utf-8").splitlines():
  l,i,p,person,n,g,tense,surface=line.split("\t")
  cells.setdefault((l,i,p,person,n,g,tense),set()).add(surface)
  readings.setdefault((l,p,surface),set()).add(i)
  pos_by_id.setdefault((l,i),set()).add(p)
 def nominal_cell(l,i):
  hits=[(g,next(iter(v))) for g in ("m","f") if len(v:=cells.get((l,i,"noun","-","sg",g,"-"),set()))==1]
  return hits[0] if len(hits)==1 and len(readings[l,"noun",hits[0][1]])==1 else None
 def verbal_cell(l,i,pos):
  v=cells.get((l,i,pos,"3","sg","-","present"),set())
  return next(iter(v)) if len(v)==1 and len(readings[l,pos,next(iter(v))])==1 else None
 by_verb={}
 for r in records:by_verb.setdefault(tuple(r["row"][:2]),{}).setdefault(r["role"],[]).append(r)
 counts={}
 for (sl,src),slots in sorted(by_verb.items()):
  if "rolegraph_" not in src or counts.get(sl,0)>=8 or "subj" not in slots:continue
  tl="pt-BR" if sl=="es" else "es";pos="vt" if src.startswith(("es_framet_","pt_framet_")) else "vi"
  for sr in slots["subj"]:
   tgt=sr["row"][3];ss=nominal_cell(sl,sr["source_id"]);ts=nominal_cell(tl,sr["target_id"])
   sv=verbal_cell(sl,src,pos);tv=verbal_cell(tl,tgt,pos)
   if not ss or not ts or not sv or not tv:continue
   article=lambda l,g:("el" if g=="m" else "la") if l=="es" else ("o" if g=="m" else "a")
   left=article(sl,ss[0]).capitalize()+" "+ss[1]+" "+sv
   right=article(tl,ts[0]).capitalize()+" "+ts[1]+" "+tv
   if pos=="vt":
    choices=[]
    for ob in slots.get("obj",[]):
     so=nominal_cell(sl,ob["source_id"]);to=nominal_cell(tl,ob["target_id"])
     if so and to:choices.append((so,to))
    if not choices:continue
    so,to=choices[0]
    cases.append((sl,tl,left+".",None))
    left+=" "+article(sl,so[0])+" "+so[1];right+=" "+article(tl,to[0])+" "+to[1]
   cases.append((sl,tl,left+".",right+"."))
   counts[sl]=counts.get(sl,0)+1;break
 print("DIRECTIONAL_ROLE_GRAPH_GENERALISATION_FIXTURES",len(records),counts)
 # Independently extracted lexical and morphology evidence is exercised
 # through the actual native parser and target generator. No frozen
 # sentence or reference is loaded by this test program.
 inventory_path=a.pack/"directional-nominal-inventory-evidence.json"
 if inventory_path.exists():
  inventory=json.loads(inventory_path.read_text(encoding="utf-8"))
  mappings={}
  for name in ("es-ptBR.tsv","ptBR-es.tsv"):
   for line in (a.pack/name).read_text(encoding="utf-8").splitlines():
    row=line.split("\t")
    if len(row)==7:mappings[row[0],row[1]]=row
  # Only concrete, countable nominal identities with an attested
  # singular cell and unambiguous noun analysis on both sides.
  countable={"artifact","object","plant"}
  counts={}
  for ev in inventory:
   sl,src,tgt=ev["source_language"],ev["source_id"],ev["target_id"]
   tl="pt-BR" if sl=="es" else "es"
   if counts.get(sl,0)>=12 or ev.get("exact_abstract_class") not in countable:continue
   ss=nominal_cell(sl,src);ts=nominal_cell(tl,tgt)
   if not ss or not ts:continue
   def indef(l,g):return ("un" if g=="m" else "una") if l=="es" else ("um" if g=="m" else "uma")
   left=("Hay" if sl=="es" else "Há")+" "+indef(sl,ss[0])+" "+ss[1]+"."
   right=("Hay" if tl=="es" else "Há")+" "+indef(tl,ts[0])+" "+ts[1]+"."
   cases.append((sl,tl,left,right));counts[sl]=counts.get(sl,0)+1
  print("DIRECTIONAL_NOMINAL_INVENTORY_FIXTURES",len(inventory),counts)
 speaker_path=a.pack/"speaker-role-evidence.json"
 if speaker_path.exists():
  speakers=json.loads(speaker_path.read_text(encoding="utf-8"))
  counts={}
  for ev in speakers:
   sl,src,pron,tgt=ev["row"];tl="pt-BR" if sl=="es" else "es"
   pos="vt" if src.startswith(("es_framet_","pt_framet_")) else "vi"
   n="sg" if pron=="i" else "pl"
   def speaker_cell(l,i):
    v=cells.get((l,i,pos,"1",n,"-","present"),set())
    return next(iter(v)) if len(v)==1 and len(readings[l,pos,next(iter(v))])==1 else None
   sv=speaker_cell(sl,src);tv=speaker_cell(tl,tgt)
   if not sv or not tv:continue
   def subject(l):return ("Yo" if pron=="i" else "Nosotros") if l=="es" else ("Eu" if pron=="i" else "Nós")
   left=subject(sl)+" "+sv;right=subject(tl)+" "+tv
   if pos=="vt":
    options=[]
    for ob in by_verb.get((sl,src),{}).get("obj",[]):
     ss=nominal_cell(sl,ob["source_id"]);ts=nominal_cell(tl,ob["target_id"])
     if ss and ts:options.append((ss,ts))
    if not options:continue
    ss,ts=options[0]
    def article(l,g):return ("el" if g=="m" else "la") if l=="es" else ("o" if g=="m" else "a")
    cases.append((sl,tl,left+".",None))
    left+=" "+article(sl,ss[0])+" "+ss[1];right+=" "+article(tl,ts[0])+" "+ts[1]
   cases.append((sl,tl,left+".",right+"."));counts[sl]=counts.get(sl,0)+1
  print("DIRECTIONAL_SPEAKER_ROLE_FIXTURES",len(speakers),counts)
# Exercise feature-cell admission independently from frozen sentences.
partial_path=a.pack/"partial-pure-valency-evidence.json"
if partial_path.exists():
 records=json.loads(partial_path.read_text(encoding="utf-8"))
 by_lex={(r["source_language"],r["source_lemma"]):r for r in records}
 fixture_count=0
 for sl,tl,lemma,left,right,object_left,object_right in [
  ("es","pt-BR","almorzar","Yo almorcé","Eu almocei","",""),
  ("pt-BR","es","almoçar","Eu almocei","Yo almorcé","",""),
  ("es","pt-BR","reabrir","Yo reabrí","Eu reabri"," el aeropuerto"," o aeroporto"),
  ("pt-BR","es","reabrir","Eu reabri","Yo reabrí"," o aeroporto"," el aeropuerto"),
 ]:
  ev=by_lex.get((sl,lemma))
  if not ev or ["1","sg","past",left.split()[-1],right.split()[-1]] not in ev["attested_shared_finite_cells"]:continue
  cases.append((sl,tl,left+object_left+".",right+object_right+"."))
  if object_left:cases.append((sl,tl,left+".",None))
  fixture_count+=1
 print("PARTIAL_PURE_VALENCY_FIXTURES",len(records),fixture_count)
# Productive omitted first-person subjects are tested with the actual
# independently certified inflection cells, never frozen corpus text.
first_person_path=a.pack/"automatic-first-person-evidence.json"
if first_person_path.exists():
 records=json.loads(first_person_path.read_text(encoding="utf-8"))
 maps={}
 for name in ("es-ptBR.tsv","ptBR-es.tsv"):
  for line in (a.pack/name).read_text(encoding="utf-8").splitlines():
   row=line.split("\t");maps[row[0],row[1]]=row
 tested=collections.Counter()
 for record in records:
  sl,src,tl,tgt,p,n,tense,surface,target=record["row"]
  if tested[sl]>=18:continue
  pron=("Yo" if n=="sg" else "Nosotros") if tl=="es" else ("Eu" if n=="sg" else "Nós")
  if maps[sl,src][4]=="vi":
   cases.append((sl,tl,surface.capitalize()+".",pron+" "+target+"."))
   cases.append((sl,tl,("No " if sl=="es" else "Não ")+surface+".",
     pron+(" no " if tl=="es" else " não ")+target+"."))
   cases.append((sl,tl,("Él " if sl=="es" else "Ele ")+surface+".",None))
   tested[sl]+=1
 # A required object must not disappear merely because the first
 # person subject has become inferable. The positive transitive case
 # is already covered by the explicit and implicit partial-frame matrix.
 for record in records:
  sl,src,tl,tgt,p,n,tense,surface,target=record["row"]
  if maps[sl,src][4]=="vt":cases.append((sl,tl,surface.capitalize()+".",None))
 print("CERTIFIED_AUTOMATIC_FIRST_PERSON_FIXTURES",len(records),dict(tested))
# Past-anterior and conditional perfect compose with copular
# predication and agreeing passives without collapsing aspect or voice.
copular_path=a.pack/"perfect-copular-evidence.json"
if copular_path.exists():
 observed={(e["language"],e["identity"]) for e in json.loads(copular_path.read_text(encoding="utf-8"))}
 if {("es","es_be_identity"),("pt-BR","pt_be_identity")}<=observed:
  cases.extend([
   ("es","pt-BR","La leche había sido comprada.","O leite tinha sido comprado."),
   ("pt-BR","es","O leite tinha sido comprado.","La leche había sido comprada."),
   ("es","pt-BR","Las puertas habrían sido abiertas.","As portas teriam sido abertas."),
   ("pt-BR","es","As portas teriam sido abertas.","Las puertas habrían sido abiertas."),
   ("es","pt-BR","La leche no había sido comprada por la profesora.","O leite não tinha sido comprado pela professora."),
   ("pt-BR","es","O leite não tinha sido comprado pela professora.","La leche no había sido comprada por la profesora."),
   ("es","pt-BR","La leche había sido comprado.",None),
   ("pt-BR","es","O leite tinha sido comprada.",None),
   ("es","pt-BR","La leche ha sido comprada.",None),
   ("pt-BR","es","O leite tem sido comprado.",None),
  ])
 if {("es","es_be_state"),("pt-BR","pt_be_state")}<=observed:
  cases.extend([
   ("es","pt-BR","Ella había estado cansada.","Ela tinha estado cansada."),
   ("pt-BR","es","Ela tinha estado cansada.","Ella había estado cansada."),
   ("es","pt-BR","Ella habría estado muy cansada.","Ela teria estado muito cansada."),
   ("pt-BR","es","Ela teria estado muito cansada.","Ella habría estado muy cansada."),
   ("es","pt-BR","Ella había estado cansado.",None),
   ("pt-BR","es","Ela tinha estado cansado.",None),
  ])
# Independent compositional matrix: same semantic roles in different
# orders, with varying lexical cores and adversarial competing roles.
if (a.pack/"event-adjunct-chart.tsv").exists():
 for es,pt in [
  ("Ella escribe bien aquí.","Ela escreve bem aqui."),
  ("Ella lee el libro cuidadosamente en la biblioteca.","Ela lê o livro cuidadosamente na biblioteca."),
  ("Ella trabajó aquí durante 2 semanas.","Ela trabalhou aqui durante 2 semanas."),
  ("Ella trabaja aquí temprano.","Ela trabalha aqui cedo."),
  ("Ella escribe bien aquí durante la semana.","Ela escreve bem aqui durante a semana."),
  ("Ella lee el libro en la biblioteca cuidadosamente.","Ela lê o livro na biblioteca cuidadosamente."),
  ("Ella escribe bien temprano.","Ela escreve bem cedo."),
 ]:
  cases.extend([("es","pt-BR",es,pt),("pt-BR","es",pt,es)])
 cases.extend([
  ("es","pt-BR","Ella escribe bien mal.",None),
  ("pt-BR","es","Ela escreve bem mal.",None),
  ("es","pt-BR","Ella trabaja aquí en la escuela.",None),
  ("pt-BR","es","Ela trabalha aqui na escola.",None),
  ("es","pt-BR","Ella quiere escribir bien aquí.",None),
  ("pt-BR","es","Ela quer escrever bem aqui.",None),
  ("es","pt-BR","Ella escribe bien aquí durante el libro.",None),
  ("pt-BR","es","Ela escreve bem aqui durante o livro.",None),
 ])
if (a.pack/"predicate-coordination.tsv").exists():
 cases.extend([
  ("es","pt-BR","La casa es grande y bonita.","A casa é grande e bonita."),
  ("pt-BR","es","A casa é grande e bonita.","La casa es grande y bonita."),
  ("es","pt-BR","El libro es pequeño o caro.","O livro é pequeno ou caro."),
  ("pt-BR","es","O livro é pequeno ou caro.","El libro es pequeño o caro."),
  ("es","pt-BR","¿La casa es grande o pequeña?","A casa é grande ou pequena?"),
  ("pt-BR","es","A casa é grande ou pequena?","¿La casa es grande o pequeña?"),
  ("es","pt-BR","La casa es grande y muy bonita y cara.","A casa é grande e muito bonita e cara."),
  ("pt-BR","es","A casa é grande e muito bonita e cara.","La casa es grande y muy bonita y cara."),
  ("es","pt-BR","La casa es grande y bonito.",None),
  ("pt-BR","es","A casa é grande e bonito.",None),
  ("es","pt-BR","La casa es grande y cansada.",None),
  ("pt-BR","es","A casa é grande e cansada.",None),
  ("es","pt-BR","La casa es grande y bonita o cara.",None),
  ("pt-BR","es","A casa é grande e bonita ou cara.",None),
 ])
# Generate held-out combinations of independently compiled human
# subject permissions and finite cells (no evaluation corpus access).
# Use only unambiguous source forms and complete target cells.
subject_path=a.pack/"nominal-subject-evidence.json"
if subject_path.exists():
 records=[x for x in json.loads(subject_path.read_text(encoding="utf-8")) if x.get("scope","").startswith("productive generic human subject")]
 cells=collections.defaultdict(set);surfaces=collections.defaultdict(set)
 for line in (a.pack/"forms.tsv").read_text(encoding="utf-8").splitlines():
  l,i,p,person,n,g,tense,surface=line.split("\t")
  cells[l,i,p,person,n,g,tense].add(surface);surfaces[l,p,surface].add(i)
 def unique(l,i,p,person,n,g,tense):
  v=cells.get((l,i,p,person,n,g,tense),set())
  if len(v)!=1:return None
  surface=next(iter(v))
  return surface if surfaces[l,p,surface]=={i} else None
 def subject(l,i):
  out=[(g,v) for g in ("m","f") if (v:=unique(l,i,"noun","-","sg",g,"-"))]
  return out[0] if len(out)==1 else None
 def article(l,g):
  return ("el" if g=="m" else "la") if l=="es" else ("o" if g=="m" else "a")
 counts=collections.Counter()
 for ev in records:
  sl,src,ns,tgt,nt=ev["row"];tl="pt-BR" if sl=="es" else "es"
  if not src[3:].startswith("framev_") or counts[sl]>=12:continue
  sn,tn=subject(sl,ns),subject(tl,nt)
  sv,tv=unique(sl,src,"vi","3","sg","-","past"),unique(tl,tgt,"vi","3","sg","-","past")
  wrong=unique(sl,src,"vi","3","pl","-","past")
  if not sn or not tn or not sv or not tv or not wrong or wrong==sv:continue
  left=(article(sl,sn[0])+" "+sn[1]).capitalize()
  right=(article(tl,tn[0])+" "+tn[1]).capitalize()
  cases.extend([(sl,tl,left+" "+sv+".",right+" "+tv+"."),(sl,tl,left+" "+wrong+".",None)])
  counts[sl]+=1
 print("PRODUCTIVE_HUMAN_SUBJECT_FIXTURES",len(records),dict(counts))
# Cross-compose new role frames with independent overt subjects and
# agreement cells. No frozen sentence is loaded here.
if (a.pack/"joint-core-evidence.json").exists():
 joint_records=[e for e in json.loads((a.pack/"joint-core-evidence.json").read_text(encoding="utf-8")) if e.get("scope")=="typed_joint_core"]
 cells=collections.defaultdict(set);surfaces=collections.defaultdict(set)
 for line in (a.pack/"forms.tsv").read_text(encoding="utf-8").splitlines():
  l,i,p,person,n,g,tense,surface=line.split("\t")
  cells[l,i,p,person,n,g,tense].add(surface);surfaces[l,p,surface].add(i)
 def joint_cell(l,i,p,person,n,g,tense):
  v=cells[l,i,p,person,n,g,tense]
  if len(v)!=1:return None
  surface=next(iter(v))
  return surface if surfaces[l,p,surface]=={i} else None
 def joint_np(l,i):
  noun=[(g,s) for g in ("m","f") if (s:=joint_cell(l,i,"noun","-","sg",g,"-"))]
  if len(noun)!=1:return None
  g,s=noun[0];return (("el" if g=="m" else "la") if l=="es" else ("o" if g=="m" else "a"))+" "+s
 tested=collections.Counter();seen=set()
 for e in joint_records:
  sl,src,kind,sub,obj,tgt,tsub,tobj=e["row"];tl="pt-BR" if sl=="es" else "es"
  pos="vi" if obj=="-" else "vt"
  if tested[sl,pos]>=12 or (sl,src) in seen:continue
  if kind=="noun":
   left,right=joint_np(sl,sub),joint_np(tl,tsub);person,num="3","sg"
  elif sub=="i":
   left,right=("yo","eu") if sl=="es" else ("eu","yo");person,num="1","sg"
  else:continue
  if not left or not right:continue
  sv=joint_cell(sl,src,pos,person,num,"-","past");tv=joint_cell(tl,tgt,pos,person,num,"-","past")
  if not sv or not tv:continue
  left=left.capitalize()+" "+sv;right=right.capitalize()+" "+tv
  if obj!="-":
   a1,b1=joint_np(sl,obj),joint_np(tl,tobj)
   if not a1 or not b1:continue
   cases.append((sl,tl,left+".",None))
   left+=" "+a1;right+=" "+b1
  cases.append((sl,tl,left+".",right+"."))
  wrong=joint_cell(sl,src,pos,"3","pl","-","past")
  if wrong and wrong!=sv:cases.append((sl,tl,left.replace(" "+sv," "+wrong,1)+".",None))
  tested[sl,pos]+=1;seen.add((sl,src))
 print("TYPED_JOINT_CORE_FIXTURES",len(joint_records),dict(tested))
if (a.pack/"discourse-clitics.tsv").exists():
 # Independent examples exercise gender-changing lexical transfer,
 # number, overt subject, negative second proposition and ambiguity.
 cases.extend([
  ("es","pt-BR","Yo compré la leche y ella la bebió.","Eu comprei o leite e ela o bebeu."),
  ("pt-BR","es","Eu comprei o leite e ela o bebeu.","Yo compré la leche y ella la bebió."),
  ("es","pt-BR","Yo escribí una carta y él la leyó.","Eu escrevi uma carta e ele a leu."),
  ("pt-BR","es","Eu escrevi uma carta e ele a leu.","Yo escribí una carta y él la leyó."),
  ("es","pt-BR","Yo compré los libros y ella los leyó.","Eu comprei os livros e ela os leu."),
  ("pt-BR","es","Eu comprei os livros e ela os leu.","Yo compré los libros y ella los leyó."),
  ("es","pt-BR","Yo compré la leche y ella no la bebió.","Eu comprei o leite e ela não o bebeu."),
  ("pt-BR","es","Eu comprei o leite e ela não o bebeu.","Yo compré la leche y ella no la bebió."),
  ("es","pt-BR","Yo compré la leche y ella lo bebió.",None),
  ("pt-BR","es","Eu comprei o leite e ela a bebeu.",None),
  ("es","pt-BR","Yo no compré la leche y ella la bebió.",None),
  ("pt-BR","es","Eu não comprei o leite e ela o bebeu.",None),
  ("es","pt-BR","Ella la bebió.",None),
  ("pt-BR","es","Ela o bebeu.",None),
  ("es","pt-BR","Yo compré la leche y ella la leyó.",None),
  ("pt-BR","es","Eu comprei o leite e ela o leu.",None),
 ])
# Exercise the admitted bilingual role with separately compiled finite
# and nominal cells, not a sentence copied from the evidence corpus.
role_path=a.pack/"curated-object-extension-evidence.json"
if role_path.exists():
 records=json.loads(role_path.read_text(encoding="utf-8"))
 cells=collections.defaultdict(set); analyses=collections.defaultdict(set)
 for line in (a.pack/"forms.tsv").read_text(encoding="utf-8").splitlines():
  l,i,p,person,n,g,tense,surface=line.split("\t")
  cells[l,i,p,person,n,g,tense].add(surface)
  analyses[l,p,surface].add((i,person,n,g,tense))
 def role_cell(l,i,p,person,n,g,tense):
  v=cells[l,i,p,person,n,g,tense]
  if len(v)!=1:return None
  surface=next(iter(v))
  return surface if analyses[l,p,surface]=={(i,person,n,g,tense)} else None
 def role_np(l,i):
  nouns=[(g,s) for g in ("m","f") if (s:=role_cell(l,i,"noun","-","sg",g,"-"))]
  if len(nouns)!=1:return None
  g,s=nouns[0]
  return (("el" if g=="m" else "la") if l=="es" else ("o" if g=="m" else "a"))+" "+s
 checked=collections.Counter()
 for e in records:
  sl,src,ns,tgt,nt=e["row"];tl="pt-BR" if sl=="es" else "es"
  if checked[sl]>=24:continue
  sn,tn=role_np(sl,ns),role_np(tl,nt)
  sv,tv=role_cell(sl,src,"vt","1","sg","-","past"),role_cell(tl,tgt,"vt","1","sg","-","past")
  wrong=role_cell(sl,src,"vt","3","sg","-","past")
  if not sn or not tn or not sv or not tv or not wrong or wrong==sv:continue
  subject,dest=("Yo","Eu") if sl=="es" else ("Eu","Yo")
  cases.extend([(sl,tl,subject+" "+sv+" "+sn+".",dest+" "+tv+" "+tn+"."),
                (sl,tl,subject+" "+wrong+" "+sn+".",None)])
  checked[sl]+=1
 print("CURATED_OBJECT_EXTENSION_FIXTURES",len(records),dict(checked))
if (a.pack/"demonstrative-composition.tsv").exists():
 # Independent compositional cases: gender-changing nouns, number,
 # semantic distance, direct objects, predication and agreement.
 pairs=[
  ("Yo vivo en esta ciudad.","Eu vivo nesta cidade."),
  ("Ella trabaja en ese hospital.","Ela trabalha nesse hospital."),
  ("Nosotros viviremos en aquellas ciudades.","Nós viveremos naquelas cidades."),
  ("Ella está en aquel hotel.","Ela está naquele hotel."),
  ("Ella llegó a aquella escuela.","Ela chegou àquela escola."),
  ("Ella salió de ese hospital.","Ela saiu desse hospital."),
  ("Esto es importante.","Isto é importante."),
  ("Eso no es difícil.","Isso não é difícil."),
  ("Aquello es pequeño.","Aquilo é pequeno."),
  ("Yo vi eso.","Eu vi isso."),
  ("Ella no leyó esto.","Ela não leu isto."),
 ]
 for es,pt in pairs:cases.extend([("es","pt-BR",es,pt),("pt-BR","es",pt,es)])
 cases.extend([
  # First-person plural present/past is syncretic in both languages.
  # Preserve the ambiguity instead of choosing a tense to pass.
  ("es","pt-BR","Nosotros vivimos en aquellas ciudades.",None),
  ("pt-BR","es","Nós vivemos naquelas cidades.",None),
  ("pt-BR","es","Eu vivo nesta hospital.",None),
  ("pt-BR","es","Ela trabalha em esse hospital.",None),
  ("pt-BR","es","Ela saiu de esse hospital.",None),
  ("pt-BR","es","Ela chegou àquele escola.",None),
  ("es","pt-BR","Esto son importantes.",None),
  ("pt-BR","es","Isso é pequena.",None),
  ("es","pt-BR","Esto duerme.",None),
  ("pt-BR","es","Aquilo dorme.",None),
  ("es","pt-BR","Ella visitó a eso.",None),
 ])
if (a.pack/"language-domain-evidence.json").exists():
 domain=json.loads((a.pack/"language-domain-evidence.json").read_text(encoding="utf-8"))
 for record in domain["names"][:12]:
  es=record["labels"]["es"];pt=record["labels"]["pt-BR"]
  for role,ev,pv in (("speak_language","hablo","falo"),("learn","aprendo","aprendo"),("study_obj","estudio","estudo")):
   if role not in domain["roles"]:continue
   cases.extend([("es","pt-BR","Yo "+ev+" "+es+".","Eu "+pv+" "+pt+"."),
                 ("pt-BR","es","Eu "+pv+" "+pt+".","Yo "+ev+" "+es+".")])
  # Inanimate language identity cannot be promoted to a sleeping agent
  # or physically consumed object, nor can a verb take wrong agreement.
  cases.extend([("es","pt-BR","El "+es+" duerme.",None),
                ("pt-BR","es","O "+pt+" dorme.",None),
                ("es","pt-BR","Yo como "+es+".",None),
                ("pt-BR","es","Eu como "+pt+".",None)])
 print("TYPED_LANGUAGE_DOMAIN_FIXTURES",len(domain["names"]),domain["roles"])
generation_only_cases=set()
domain_file=a.pack/"contextual-domain-evidence.json"
if domain_file.exists():
 domain=json.loads(domain_file.read_text(encoding="utf-8"))
 cells=collections.defaultdict(set);source_readings=collections.defaultdict(set)
 generated_only={tuple(x.split("\t")) for x in (a.pack/"generation-only-identities.tsv").read_text(encoding="utf-8").splitlines()}
 active_source_tokens=collections.defaultdict(set);target_only_forms=[]
 import unicodedata
 def normalized_token(s):return unicodedata.normalize("NFC",s).casefold()
 for line in (a.pack/"forms.tsv").read_text(encoding="utf-8").splitlines():
  l,i,p,person,n,g,tense,surface=line.split("\t")
  cells[l,i,p,person,n,g,tense].add(surface)
  if (l,i) not in generated_only:
   source_readings[l,p,surface].add((i,person,n,g,tense))
   active_source_tokens[l].update(normalized_token(surface).split())
  else:
   assert p=="noun" and surface.isalpha()
   target_only_forms.append((l,i,n,g,surface))
 alias_path=a.pack/"analysis-only-forms.tsv"
 if alias_path.exists():
  for line in alias_path.read_text(encoding="utf-8").splitlines():
   l,i,p,person,n,g,tense,surface,canonical=line.split("\t")
   assert (l,i) not in generated_only
   active_source_tokens[l].update(normalized_token(surface).split())
   source_readings[l,p,surface].add((i,person,n,g,tense))
 mapped_source=set();mapped_target=set()
 for filename in ("es-ptBR.tsv","ptBR-es.tsv"):
  for line in (a.pack/filename).read_text(encoding="utf-8").splitlines():
   sl,src,tl,tgt,sp,tp,_=line.split("\t")
   mapped_source.add((sl,src));mapped_target.add((tl,tgt))
 assert not (generated_only&mapped_source) and generated_only<=mapped_target
 # Exercise the actual native analysis index, not just TSV membership.
 # A spelling with an independent source reading is intentionally not
 # tested as unknown: directional isolation must not suppress that reading.
 articles={("es","m","sg"):"el",("es","f","sg"):"la",("es","m","pl"):"los",("es","f","pl"):"las",
           ("pt-BR","m","sg"):"o",("pt-BR","f","sg"):"a",("pt-BR","m","pl"):"os",("pt-BR","f","pl"):"as"}
 for l,i,n,g,surface in sorted(set(target_only_forms)):
  if normalized_token(surface) in active_source_tokens[l]:continue
  assert (l,g,n) in articles
  tl="pt-BR" if l=="es" else "es"
  sentence=("Yo leo " if l=="es" else "Eu leio ")+articles[l,g,n]+" "+surface+"."
  case=(l,sentence)
  if case in generation_only_cases:continue
  generation_only_cases.add(case)
  cases.append((l,tl,sentence,None))
 print("GENERATION_ONLY_REVERSE_ISOLATION_FIXTURES",len(generation_only_cases))
 def exact_cell(l,i,p,person,n,g,tense,source=False):
  v=cells[l,i,p,person,n,g,tense]
  if len(v)!=1:return None
  surface=next(iter(v))
  if source and source_readings[l,p,surface]!={(i,person,n,g,tense)}:return None
  return surface
 def domain_np(l,i,source=False,n="sg"):
  found=[(g,s) for g in ("m","f") if (s:=exact_cell(l,i,"noun","-",n,g,"-",source))]
  if len(found)!=1:return None
  g,s=found[0]
  det={("es","m","sg"):"el",("es","f","sg"):"la",("pt-BR","m","sg"):"o",("pt-BR","f","sg"):"a",
       ("es","m","pl"):"los",("es","f","pl"):"las",("pt-BR","m","pl"):"os",("pt-BR","f","pl"):"as"}[l,g,n]
  return det+" "+s
 checked=collections.Counter()
 for e in domain:
  sl,src,verb,tgt,target_verb=e["row"];tl="pt-BR" if sl=="es" else "es"
  assert (tl,tgt) in generated_only and e["covered_synsets"] and set(e["covered_synsets"])<=set(e["target_context_synsets"])
  if checked[sl]>=16:continue
  if any(k in verb for k in ("rolegraph_","joint_","udctx_","synslot_")):continue
  sv=exact_cell(sl,verb,"vt","1","sg","-","present",True);tv=exact_cell(tl,target_verb,"vt","1","sg","-","present")
  if not sv or not tv:continue
  p,q=("Yo","Eu") if sl=="es" else ("Eu","Yo")
  for n in ("sg","pl"):
   left,right=domain_np(sl,src,True,n),domain_np(tl,tgt,False,n)
   if not left or not right:continue
   cases.extend([(sl,tl,p+" "+sv+" "+left+".",q+" "+tv+" "+right+"."),
                 (sl,tl,p+(" no " if sl=="es" else " não ")+sv+" "+left+".",q+(" não " if tl=="pt-BR" else " no ")+tv+" "+right+"."),
                 (sl,tl,left.capitalize()+(" duerme." if sl=="es" else " dorme."),None)])
   checked[sl]+=1
 print("CONTEXTUAL_ARGUMENT_DOMAIN_FIXTURES",len(domain),dict(checked))
closure_file=a.pack/"directional-feature-closure-evidence.json"
if closure_file.exists():
 closure=json.loads(closure_file.read_text(encoding="utf-8"))
 import re
 expanded=[];seen={(sl,tl,src) for sl,tl,src,_ in cases}
 for e in closure["analysis_only"]:
  sl,ident,pos,p,n,g,tense,alias=e["row"];canonical=e["canonical"]
  assert canonical!=alias and len(set(e["sources"]))>=2
  for source,target,src,expected in cases:
   if source!=sl or expected is None:continue
   pattern=r"(?<!\w)"+re.escape(canonical)+r"(?!\w)"
   def replacement(m):
    return alias.capitalize() if m.group(0)[0].isupper() else alias
   changed,nsubs=re.subn(pattern,replacement,src,count=1,flags=re.IGNORECASE)
   if nsubs and (source,target,changed) not in seen:
    expanded.append((source,target,changed,expected));seen.add((source,target,changed));break
 # Exercise source-only variants even when the authored suite has no
 # sentence containing the canonical surface. Keep both source
 # recognition and the reverse canonical-generation path explicit.
 form_rows=[tuple(row.split("\t")) for row in (a.pack/"forms.tsv").read_text(encoding="utf-8").splitlines()]
 source_variants={tuple(row.split("\t")) for row in (a.pack/"analysis-only-forms.tsv").read_text(encoding="utf-8").splitlines()}
 directions={}
 for filename in ("es-ptBR.tsv","ptBR-es.tsv"):
  for row in (a.pack/filename).read_text(encoding="utf-8").splitlines():
   sl,src,tl,tgt,sp,tp,_=row.split("\t");directions[sl,src]=(tl,tgt,sp,tp)
 for e in closure["analysis_only"]:
  sl,ident,pos,p,n,g,tense,alias=e["row"];canonical=e["canonical"]
  assert tuple(e["row"])+(canonical,) in source_variants
  assert tuple(e["row"]) not in form_rows
  assert (sl,ident,pos,p,n,g,tense,canonical) in form_rows
  tl,tgt,sp,tp=directions[sl,ident]
  if sp!="vi" or tp!="vi" or p!="3" or n!="sg" or tense!="past":continue
  target={row[7] for row in form_rows if row[:7]==(tl,tgt,tp,p,n,g,tense)}
  if len(target)!=1:continue
  tv=next(iter(target));subject,translated=("Ella","Ela") if sl=="es" else ("Ela","Ella")
  expected=translated+" "+tv+"."
  for surface in (alias,canonical):
   case=(sl,tl,subject+" "+surface+".",expected)
   if case[:3] not in seen:expanded.append(case);seen.add(case[:3])
  # A source-only alternative must not be selected by reverse generation.
  if directions.get((tl,tgt))==(sl,ident,tp,sp):
   case=(tl,sl,expected,subject+" "+canonical+".")
   if case[:3] not in seen:expanded.append(case);seen.add(case[:3])
  wrong_subject="Ellas" if sl=="es" else "Elas"
  case=(sl,tl,wrong_subject+" "+alias+".",None)
  if case[:3] not in seen:expanded.append(case);seen.add(case[:3])
 for e in closure["canonical_cells"]:
  assert tuple(e["row"]) in form_rows
  assert len(set(e["sources"]))>=2
 cases.extend(expanded)
 print("DIRECTIONAL_FEATURE_CLOSURE_FIXTURES",len(closure["analysis_only"]),len(closure["canonical_cells"]),len(expanded))
if (a.pack/"inflected-locative-subject.tsv").exists():
 # Independent finite-subject, tense and locative composition tests.
 # The frozen sentences are not used as fixtures.
 cases.extend([
  ("es","pt-BR","Estoy allí.","Eu estou ali."),
  ("pt-BR","es","Estou ali.","Yo estoy allí."),
  ("es","pt-BR","Estaremos aquí.","Nós estaremos aqui."),
  ("pt-BR","es","Estaremos aqui.","Nosotros estaremos aquí."),
  ("es","pt-BR","Estoy cerca del hospital.","Eu estou perto do hospital."),
  ("pt-BR","es","Estou perto do hospital.","Yo estoy cerca del hospital."),
  ("es","pt-BR","Estaba aquí.",None),
  ("pt-BR","es","Estava aqui.",None),
  ("es","pt-BR","Esté allí.",None),
  ("pt-BR","es","Esteja ali.",None),
  ("es","pt-BR","Hay un libro allí.","Há um livro ali."),
  ("pt-BR","es","Há um livro ali.","Hay un libro allí."),
  ("es","pt-BR","No hay una escuela aquí.","Não há uma escola aqui."),
  ("pt-BR","es","Não há uma escola aqui.","No hay una escuela aquí."),
  ("es","pt-BR","Hay los libros allí.",None),
  ("pt-BR","es","Há os livros ali.",None),
 ])
if (a.pack/"activity-complement.tsv").exists():
 cases.extend([
  ("es","pt-BR","Me gusta nadar.","Eu gosto de nadar."),
  ("pt-BR","es","Eu gosto de nadar.","Me gusta nadar."),
  ("es","pt-BR","Nos gusta leer los libros.","Nós gostamos de ler os livros."),
  # Brazilian gostamos is present/past syncretic; never guess.
  ("pt-BR","es","Nós gostamos de ler os livros.",None),
  ("es","pt-BR","Nos gustará leer los libros.","Nós gostaremos de ler os livros."),
  ("pt-BR","es","Nós gostaremos de ler os livros.","Nos gustará leer los libros."),
  ("es","pt-BR","No me gusta escribir la carta.","Eu não gosto de escrever a carta."),
  ("pt-BR","es","Eu não gosto de escrever a carta.","No me gusta escribir la carta."),
  ("es","pt-BR","Me gustan nadar.",None),
  ("pt-BR","es","Eu gosto nadar.",None),
  ("es","pt-BR","Me gusta él nadar.",None),
  ("pt-BR","es","Nós gosto de nadar.",None),
 ])
outputs={}
for sl,tl in sorted({(sl,tl) for sl,tl,_,_ in cases}):
 inputs=[src for source,target,src,_ in cases if (source,target)==(sl,tl)]
 assert all("\n" not in src and "\r" not in src for src in inputs)
 cmd=[str(a.cli.resolve()),str(a.pack.resolve()),sl,tl,"--batch"]
 payload="".join(src+"\n" for src in inputs)
 expected=subprocess.run(cmd,input=payload.encode(),capture_output=True,check=True,timeout=30)
 shuffled=subprocess.run(cmd,input="".join(src+"\n" for src in reversed(inputs)).encode(),capture_output=True,check=True,timeout=30)
 lines=expected.stdout.splitlines();repeat=list(reversed(shuffled.stdout.splitlines()))
 assert len(lines)==len(inputs) and lines==repeat
 for src,line in zip(inputs,lines):
  key=(sl,tl,src)
  assert key not in outputs or outputs[key]==line
  outputs[key]=line
results=[]
for sl,tl,src,expect in cases:
 d=json.loads(outputs[sl,tl,src])
 ok=(d["status"]==0 and d["text"]==expect) if expect is not None else d["status"]==1 and not d["text"]
 if (sl,src) in context_cases:ok=ok and d["reason"]=="unresolved_source_ambiguity"
 if (sl,src) in generation_only_cases:ok=ok and d["reason"]=="unknown_lexical_form"
 results.append({"source":sl,"target":tl,"input":src,"expected":expect,"actual":d,"pass":ok})
 print(("PASS" if ok else "FAIL"),sl,src,"=>",d["text"] or d["reason"])
a.out.mkdir(parents=True,exist_ok=True)
(a.out/"development-results.json").write_text(json.dumps(results,ensure_ascii=False,indent=2)+"\n")
print("STAGE_B_DEVELOPMENT",sum(x["pass"] for x in results),len(results))
raise SystemExit(0 if all(x["pass"] for x in results) else 1)
