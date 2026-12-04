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
("es","pt-BR","Yo leo el libro. Ella duerme.",None),
("es","pt-BR","Yo leo 5 libros.",None),
("pt-BR","es","Eu preciso de o livro.",None)
]
results=[]
for sl,tl,src,expect in cases:
 cmd=[str(a.cli.resolve()),str(a.pack.resolve()),sl,tl,src]
 r=subprocess.run(cmd,capture_output=True,check=False,timeout=10)
 again=subprocess.run(cmd,capture_output=True,check=False,timeout=10)
 assert r.stdout==again.stdout and r.returncode==again.returncode
 d=json.loads(r.stdout)
 ok=(d["status"]==0 and d["text"]==expect) if expect is not None else d["status"]==1 and not d["text"]
 results.append({"source":sl,"target":tl,"input":src,"expected":expect,"actual":d,"pass":ok})
 print(("PASS" if ok else "FAIL"),sl,src,"=>",d["text"] or d["reason"])
a.out.mkdir(parents=True,exist_ok=True)
(a.out/"development-results.json").write_text(json.dumps(results,ensure_ascii=False,indent=2)+"\n")
print("STAGE_B_DEVELOPMENT",sum(x["pass"] for x in results),len(results))
raise SystemExit(0 if all(x["pass"] for x in results) else 1)
