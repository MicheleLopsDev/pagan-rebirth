// I testi del diario delle missioni (docs/53): da quests.rs di PaganRebuild (scareglow23, GPL-3.0-or-later), in inglese
// come lì e tradotti in italiano con i nomi della traduzione del gioco. Annotano solo quello che l'Avatar ha visto o si è
// sentito dire nel gioco.
package io.github.michelelopsdev.paganrebirth.ui

/** Una voce del diario: compare quando vale la condizione [whenCond] (vedi `GameTick.holds`). */
class Stage(val whenCond: String, val it: String, val en: String)

/** Una missione: il titolo, la condizione della voce che la chiude ("" = mai) e le voci. */
class Quest(val it: String, val en: String, val done: String, val stages: List<Stage>)

val QUESTS: List<Quest> = listOf(
    Quest(
        "Arrivo a Pagan", "Arrival in Pagan", "toranDead",
        listOf(
            Stage(
                "devonMet",
                "Mi sono svegliato in un mondo sconosciuto, alla deriva nel mare. Un pescatore di nome Devon mi ha tirato a riva. Questo mondo si chiama Pagan, la città qui vicino Tenebrae. Devon mi ha avvertito: Tenebrae è un luogo violento.",
                "I woke in a strange world, adrift in the sea. A fisherman named Devon pulled me ashore. This world is called Pagan, the town nearby Tenebrae. Devon warned me: Tenebrae is a place of violence.",
            ),
            Stage(
                "toranDead",
                "Sul molo hanno giustiziato un uomo di nome Toran, accusato di aver calunniato la sovrana, Mordea. Lei gli ha negato perfino la sepoltura e l'ha fatto gettare in mare.",
                "On the dock a man named Toran was executed for slandering the ruler, Mordea. She even denied him a burial and had him thrown into the sea.",
            ),
        ),
    ),
    Quest(
        "La via di casa", "The way home", "",
        listOf(
            Stage(
                "devonMet",
                "Devo trovare il modo di lasciare Pagan e tornare in Britannia. Forse a Tenebrae qualcuno può aiutarmi.",
                "I must find a way to leave Pagan and return to Britannia. Perhaps someone in Tenebrae can help.",
            ),
            Stage(
                "benticSaidMythran & !mythranMet",
                "Lo studioso Bentic mi ha parlato di un mago di nome Mythran, che vive fuori città.",
                "The scholar Bentic mentioned a mage named Mythran who lives outside the town.",
            ),
            Stage(
                "mythranMet",
                "Sono stato dal mago Mythran, nella sua strana casa. Sa molte cose su Pagan e sulla sua magia.",
                "I visited the mage Mythran in his strange house. He knows much about Pagan and its magic.",
            ),
            Stage(
                "mythDoneLeave",
                "Mythran crede che il potere dei quattro Titani chiuda la strada verso gli altri mondi. Per lasciare Pagan dovrò probabilmente prendere io stesso il potere di tutti e quattro. Mi ha consigliato di cominciare dai negromanti: vivono nel cimitero, lungo la strada che esce dalla città verso est.",
                "Mythran believes the power of the four Titans bars the way to other worlds. To leave Pagan I must probably gain the power of all four Titans myself. He advised me to begin with the necromancers: they live in the cemetery, along the road that leads east out of town.",
            ),
            Stage(
                "isApprentice",
                "Sono diventato l'apprendista del negromante Vividos. È cominciata la mia strada verso il potere di Lithos, il Titano della Terra.",
                "I have become the apprentice of the necromancer Vividos. My path to the power of Lithos, the Titan of Earth, has begun.",
            ),
            Stage(
                "blackLoreSeen",
                "Nel libro 'La distruzione del Tempio' ho letto del Grande Tempio sul monte Morgaelin e del suo obelisco di roccia nera. Per suo mezzo gli elementi presero potere e diventarono Titani. Il Distruttore lo frantumò in cinque frammenti: si dice che Lithos custodisca il Cuore della Terra nella Tomba dei Morti, che Hydros abbia posato la Lacrima dei Mari sul fondo del mare, che il Respiro del Vento sia sull'isola di Argentrock, e che il quarto pezzo l'abbiano tenuto i primi stregoni per legare il Titano del Fuoco. Dove sia la punta nessuno lo sa. Chi riunisse tutti i pezzi vicino al Grande Tempio e ridesse loro potere potrebbe rinnovare il potere dell'obelisco.",
                "In the book 'The Destruction of the Temple' I read of the Great Temple on Mount Morgaelin and its obelisk of blackrock. Through it the elements gained their power and became Titans. The Destroyer shattered it into five fragments: Lithos is said to keep the Heart of Earth in the Tomb of the Dead, Hydros laid the Tear of the Seas on the bottom of the sea, the Breath of Wind is said to be on Argentrock Isle, and the fourth piece was kept by the first sorcerers to bind the Titan of Fire. Where the tip lies, nobody knows. Whoever joins all the pieces near the Great Temple and gives them power again might renew the power of the obelisk.",
            ),
            Stage(
                "ancientOnesMet",
                "Ho incontrato gli Antichi. Mi conoscono, sanno da dove vengo e vogliono aiutarmi. Dietro di loro c'è la tomba di Khumash-Gor, il più grande guerriero di tutti i tempi. Con lui giace un oggetto di roccia nera a forma di piccola piramide. Neanche da morto Khumash-Gor lo cederà volentieri.",
                "I met the Ancient Ones. They know me and where I come from, and they want to help me. Behind them lies the tomb of Khumash-Gor, the mightiest warrior of all time. With him lies an object of blackrock shaped like a small pyramid. Even in death Khumash-Gor will not give it up willingly.",
            ),
            Stage(
                "getPowerAO",
                "Ho la punta dell'obelisco. Gli Antichi dicono che esiste un quinto elemento, l'etere, e che il mio destino è diventarne il Titano. Per farlo devo togliere il potere agli altri Titani e trovarne le fonti. Hydros abita nel suo tempio sotterraneo; Stratos e Pyros vivono in superficie.",
                "I have the tip of the obelisk. The Ancient Ones say there is a fifth element, the ether, and that I am destined to become its Titan. To do so I must strip the other Titans of their power and find the sources of it. Hydros dwells in her underground temple; Stratos and Pyros live on the surface.",
            ),
            Stage(
                "has:442:0 & has:442:1 & has:442:2 & has:442:3 & has:442:4",
                "Ho tutti e cinque i frammenti dell'obelisco.",
                "I have all five fragments of the obelisk.",
            ),
            Stage("has:793:1", "Con il Cuore della Terra ho spezzato il potere di Lithos. Ora la pietra risplende.", "With the Heart of Earth I broke the power of Lithos. The stone now glows."),
            Stage("has:793:2", "Con la Lacrima dei Mari ho spezzato il potere di Hydros. Ora la pietra risplende.", "With the Tear of the Seas I broke the power of Hydros. The stone now glows."),
            Stage("has:793:3", "Con il Respiro del Vento ho spezzato il potere di Stratos. Ora la pietra risplende.", "With the Breath of Wind I broke the power of Stratos. The stone now glows."),
            Stage("has:793:4", "Con la Lingua di Fiamma ho spezzato il potere di Pyros. Ora la pietra risplende.", "With the Tongue of Flame I broke the power of Pyros. The stone now glows."),
            Stage("has:793:0", "Ora risplende anche la punta dell'obelisco. Sento il mio potere.", "Now the tip of the obelisk glows as well. I can feel my power."),
        ),
    ),
    Quest(
        "Il pugnale cerimoniale", "The ceremonial dagger", "lothianDead",
        listOf(
            Stage(
                "vivTold",
                "Nel cimitero ho conosciuto Vividos, allievo del negromante Lothian, che sta morendo. Mordea si è presa il pugnale cerimoniale dei negromanti. Senza di esso Vividos non può mandare Lothian da Lithos, e il re della Montagna si adirerà.",
                "In the cemetery I met Vividos, pupil of the dying necromancer Lothian. Mordea has taken the necromancers' ceremonial dagger. Without it Vividos cannot send Lothian to Lithos, and the Mountain King will grow angry.",
            ),
            Stage(
                "toldDagger",
                "Ho promesso a Vividos di riportargli il pugnale. Mordea lo tiene nelle sue stanze. Ha l'elsa d'oro e la lama serpeggiante.",
                "I promised Vividos to bring back the dagger. Mordea keeps it in her chambers. It has a golden hilt and a serpentine blade.",
            ),
            Stage(
                "lothianDead",
                "Ho portato il pugnale a Vividos. Nella Cerimonia dell'Eternità lui ha mandato Lothian da Lithos. Ora il negromante è Vividos.",
                "I brought Vividos the dagger. In the Ceremony of Eternity he sent Lothian to Lithos with it. Now Vividos himself is the necromancer.",
            ),
        ),
    ),
    Quest(
        "Apprendista dei negromanti", "Apprentice of the necromancers", "has:442:1",
        listOf(
            Stage(
                "isApprentice",
                "Vividos mi ha preso come apprendista. La biblioteca al piano di sopra del mausoleo è aperta per me.",
                "Vividos has taken me as his apprentice. The library on the upper floor of the mausoleum is open to me.",
            ),
            Stage(
                "toldReagents",
                "Devo portare a Vividos due reagenti: il cappuccio del boia, una pianta nera dalle molte foglie che cresce sotto un grande albero fra Tenebrae e il cimitero, e il gomito del morto, rametti caduti da raccogliere a Tenebrae Ovest, dove si aggirano i fantasmi.",
                "I am to bring Vividos two reagents: executioner's hood, a black plant with many leaves that grows under a large tree between Tenebrae and the cemetery, and deadman's elbows, fallen sticks from West Tenebrae, where ghosts wander.",
            ),
            Stage(
                "toldReagents & mythSticks",
                "Mythran ha sentito voci su un cerchio di alberi morti sul Plateau.",
                "Mythran has heard rumours of a circle of dead trees on the plateau.",
            ),
            Stage(
                "haveReagentsDone",
                "Vividos mi ha dato la Chiave del Custode. Con lei e l'incantesimo 'Terreno all'Aperto' posso aprire la strada per le Catacombe Superiori. Là devo interrogare gli antichi negromanti con l'incantesimo della seduta. Tutti e due gli incantesimi sono nella biblioteca; i reagenti vanno in un sacchetto.",
                "Vividos gave me the Key of the Caretaker. With it and the 'Open Ground' spell I can open the way into the Upper Catacombs. There I am to question the ancient necromancers with the seance spell. Both spells are in the library; the reagents go into a pouch.",
            ),
            Stage(
                "metNec1|metNec2|metNec3|metNec4|metNec5|metNec6",
                "Nelle catacombe ho parlato con gli spiriti degli antichi negromanti.",
                "In the catacombs I have spoken with the spirits of the ancient necromancers.",
            ),
            Stage(
                "lithosMet",
                "Sono stato davanti al trono di Lithos, il re della Montagna. Per diventare suo servitore devo seppellire Lothian nella sua terra. Il negromante mi insegnerà come.",
                "I stood before the throne of Lithos, the Mountain King. To become his servant I must bury Lothian in his earth. The necromancer is to teach me how.",
            ),
            Stage(
                "gotTheKey",
                "Vividos mi ha dato la Chiave dell'Erede. Con lei devo toccare il corpo di Lothian, che giace fuori dal mausoleo, nell'angolo nord-est delle mura.",
                "Vividos gave me the Key of the Scion. I must touch Lothian's body with it. It lies outside the mausoleum, in the northeast corner of the walls.",
            ),
            Stage("lothInterred", "Ho seppellito Lothian.", "I have buried Lothian."),
            Stage(
                "saidBirth",
                "Vividos mi ha nominato suo Erede. Ora devo andare in pellegrinaggio al luogo di nascita di Moriens e chiedere una visione. La strada passa di nuovo per le catacombe; dei segni indicano il cammino.",
                "Vividos has named me his Scion. Now I am to make a pilgrimage to the birthplace of Moriens and ask for a vision. The way leads through the catacombs again; signs point the way.",
            ),
            Stage("openBirth", "Sono arrivato al luogo di nascita di Moriens.", "I have reached the birthplace of Moriens."),
            Stage(
                "postEarthQuake",
                "Con il Teschio dei Terremoti ho provocato un terremoto. Nelle catacombe si sono aperte strade nuove.",
                "With the Skull of Quakes I caused an earthquake. New ways have opened in the catacombs.",
            ),
            Stage(
                "has:442:1",
                "Moriens aveva portato con sé il Cuore della Terra nella Città dei Morti. Ora l'ho preso io.",
                "Moriens had taken the Heart of Earth with him into the City of the Dead. Now I have taken it.",
            ),
        ),
    ),
    Quest(
        "Devon in prigione", "Devon imprisoned", "devonInRule",
        listOf(
            Stage(
                "metDevonInJail",
                "Devon è in prigione e nessuno vuole dirgli perché. Il suo amico, lo studioso Bentic, è stato giustiziato. Devon mi ha chiesto di scoprire quale fosse il crimine di Bentic. Salkind, il maggiordomo di Mordea, dovrebbe saperlo.",
                "Devon is in prison, and nobody will tell him why. His friend, the scholar Bentic, has been executed. Devon asked me to find out what Bentic's crime was. Salkind, Mordea's majordomo, should know.",
            ),
            Stage("refusedDevon & !helpDevon", "Ho rifiutato di aiutare Devon.", "I refused to help Devon."),
            Stage("helpDevon", "Ho promesso di aiutare Devon.", "I promised to help Devon."),
            Stage(
                "secondexecution|devonInRule",
                "Mi hanno sorpreso con il diario di Bentic e portato sul molo, al luogo dell'esecuzione, dove doveva morire anche Devon.",
                "I was caught with Bentic's journal and taken to the place of execution on the dock, where Devon too was to die.",
            ),
            Stage(
                "devonInRule",
                "Sul molo Devon ha sfidato Mordea: anche lui porta il potere delle maree. L'ha sconfitta, e la tirannia di Mordea è finita. Devon governerà Tenebrae come nuovo Tempestario.",
                "On the dock Devon challenged Mordea: he too carries the power of the tides. He defeated her, and Mordea's tyranny is over. Devon will rule Tenebrae as the new Tempest.",
            ),
        ),
    ),
    Quest(
        "Il fantasma di Stoertebeker", "The ghost of Stoertebeker", "readGravestone",
        listOf(
            Stage(
                "toldGhostStory",
                "Orlok mi ha raccontato del suo antenato Klaus Stoertebeker, che trovò in mare il tesoro degli antichi re ma poi fu tormentato dagli incubi. Seppellì il tesoro sulle colline e non tornò mai più. Si dice che il suo fantasma si aggiri ancora là.",
                "Orlok told of his ancestor Klaus Stoertebeker, who found the treasure of the old kings at sea but was then haunted by nightmares. He buried the treasure in the hills and never returned. His ghost is said to wander there still.",
            ),
            Stage(
                "gwillimToldDoor",
                "Gwillim mi ha messo in guardia dal fantasma: in molti sono morti cercandolo, fra loro suo fratello. Si è salvata solo Kilandra, ma ha perso il senno. Si dice che abbia una chiave che porta al fantasma. Vive vicino al mare.",
                "Gwillim warned me about the ghost: many died searching for it, his brother among them. Only Kilandra survived, but she lost her mind. She is said to have a key that leads to the ghost. She lives by the sea.",
            ),
            Stage(
                "toldAboutKey",
                "Kilandra dice che la chiave ce l'ha la sua figlia morta. Con lei, nella tomba, è al sicuro.",
                "Kilandra says her dead daughter has the key. It is safe with her in the grave.",
            ),
            Stage(
                "readGravestone",
                "Sulla tomba di Elena, la figlia di Kilandra, mi è apparso il suo fantasma e mi ha dato la chiave.",
                "At the grave of Kilandra's daughter Elena her ghost appeared and gave me the key.",
            ),
        ),
    ),
    Quest(
        "L'Ordine dell'Illuminismo", "The Order of Enlightenment", "has:442:3",
        listOf(
            Stage(
                "xavierMet|stellosMet|cyrrusMet|torwinMet",
                "Sono sull'isola di Argentrock. Qui vivono i teurghi, i discepoli di Stratos, la Titana dell'Aria. Usano una piccola parte del suo potere per guarire. Il loro capo è il cieco Stellos.",
                "I am on Argentrock Isle. Here live the theurgists, the disciples of Stratos, the Titan of Air. They use a small part of her power to heal. Their leader is the blind Stellos.",
            ),
            Stage(
                "spokeOfTests|readyForTests|attemptedWisdomTest|passedWisdomTest",
                "Chi vuole entrare nell'Ordine dell'Illuminismo deve superare delle prove. Fratello Xavier tiene le prime due: la Prova della Saggezza, cinque domande sulla vita dei teurghi, e la Prova dell'Equilibrio. I libri della biblioteca del monastero aiutano con le domande.",
                "Whoever wishes to join the Order of Enlightenment must pass tests. Brother Xavier holds the first two: the Test of Wisdom, five questions about the life of the theurgists, and the Test of Centeredness. The books in the monastery library help with the questions.",
            ),
            Stage(
                "passedWisdomTest",
                "Ho superato la Prova della Saggezza. Per la Prova dell'Equilibrio devo andare a Cimatempesta e salire sulla roccia più alta. Là devo resistere ai venti.",
                "I have passed the Test of Wisdom. For the Test of Centeredness I must go to Stormpeak and climb the highest rock. There I must withstand the winds.",
            ),
            Stage(
                "passedCenteredTest",
                "Ho superato la Prova dell'Equilibrio e posso dirmi iniziato. Ora devo cercare l'onorevole Stellos.",
                "I have passed the Test of Centeredness and may call myself an Initiate. Now I am to seek out the Honourable Stellos.",
            ),
            Stage(
                "silverMineKeyGiven",
                "Devo fabbricarmi i miei focus. Stellos mi ha dato la chiave della miniera d'argento nelle grotte sotto il monastero. Porto l'argento al fabbro Korick a Tenebrae, poi poso i focus finiti sull'Altare del Focus nel monastero e invoco Stratos.",
                "I must make my own foci. Stellos gave me the key to the silver mine in the caves beneath the monastery. I take the silver to the smith Korick in Tenebrae and lay the finished foci on the Altar of Focus in the monastery and call upon Stratos.",
            ),
            Stage("hasOwnFoci", "I miei focus sono pronti.", "My foci are finished."),
            Stage(
                "madeToraxForTest",
                "Per la terza prova devo tornare nelle grotte sotto il monastero. Chiede tutto quello che ho imparato finora.",
                "For the third test I must go into the caves beneath the monastery again. It demands everything I have learned so far.",
            ),
            Stage("passedThirdTest", "Ho superato la terza prova.", "I have passed the third test."),
            Stage(
                "focusMissing",
                "Il focus della guarigione di fratello Xavier è sparito, probabilmente rubato. Finché non si ritrova, il mio addestramento è fermo.",
                "Brother Xavier's healing focus has vanished, probably stolen. Until it is found, my training rests.",
            ),
            Stage(
                "solvedMystery",
                "Il focus della guarigione l'aveva preso lo studente Torwin. È il figlio di Toran, giustiziato a Tenebrae, e voleva riportare suo padre dalla Città dei Morti con la magia di Stratos. Poi si è gettato nel vuoto. Il focus deve tornare a Xavier.",
                "The student Torwin had taken the healing focus. He is the son of Toran, who was executed in Tenebrae, and wanted to bring his father back from the City of the Dead with Stratos' magic. Then he leapt to his death. The focus must go back to Xavier.",
            ),
            Stage("fociReturned", "Ho restituito a Xavier il suo focus della guarigione.", "I returned Xavier's healing focus to him."),
            Stage(
                "permissionToAirWalk",
                "Per l'ultima prova devo andare a Cimatempesta e mettermi fra i due pilastri neri. Per udire la voce mistica devo affidarmi del tutto alla mia fede.",
                "For the final test I am to go to Stormpeak and stand between the two black pillars. To hear the Mystic Voice I must rely wholly on my faith.",
            ),
            Stage(
                "stratosMet",
                "Ho incontrato Stratos, la Titana dell'Aria. Attraverso il Respiro del Vento i suoi figli prediletti guariscono. Dove sia nascosto lo sa solo Stellos, e Stratos non lo cederà.",
                "I met Stratos, the Titan of Air. Through the Breath of Wind her chosen children heal. Only Stellos knows where it is hidden, and Stratos will not give it up.",
            ),
            Stage(
                "has:442:3",
                "Ho preso il Respiro del Vento. Con lui il legame fra Stratos e i suoi guaritori è spezzato.",
                "I have taken the Breath of Wind. With it the bond between Stratos and her healers is broken.",
            ),
        ),
    ),
    Quest(
        "L'anello di Torwin", "Torwin's ring", "rhiangrieving",
        listOf(
            Stage(
                "has:832 & torwinJumped",
                "Ho trovato l'anello di Torwin, un dono di suo padre. Dovrebbe andare a sua madre Rhian, una tessitrice di Tenebrae.",
                "I found Torwin's ring, a gift from his father. It should go to his mother Rhian, a weaver in Tenebrae.",
            ),
            Stage("rhiangrieving", "Ho portato a Rhian l'anello di suo figlio.", "I brought Rhian her son's ring."),
        ),
    ),
    Quest(
        "La Titana dell'Acqua", "The Titan of Water", "hydrosFree",
        listOf(
            Stage("metHydros", "Ho incontrato Hydros, la Titana dell'Acqua. È prigioniera.", "I met Hydros, the Titan of Water. She is imprisoned."),
            Stage(
                "hydrosBegged",
                "Hydros mi ha chiesto di aprire il terreno accanto alla lapide dell'amata del suo carceriere, liberando le acque sul fianco della scogliera. Allora sarà libera.",
                "Hydros asked me to open the ground next to the gravestone of her captor's beloved, releasing the waters on the cliffside. Then she will be free.",
            ),
            Stage("hydrosFree", "Ho aperto il terreno, e Hydros è libera.", "I opened the ground, and Hydros is free."),
            Stage("hydrosFree=2", "Hydros vuole vendicarsi dei discendenti del suo carceriere. Sta andando da Devon!", "Hydros wants revenge on the descendants of her jailer. She is on her way to Devon!"),
        ),
    ),
    Quest(
        "La Lacrima dei Mari", "The Tear of the Seas", "has:442:2",
        listOf(
            Stage(
                "devonMentionedTear",
                "Anni fa Devon ha trovato nelle reti una grande pietra nera, più dura dell'ossidiana. La tiene ancora in un baule nell'angolo sud-ovest del suo studio, e mi ha dato la chiave.",
                "Years ago Devon found a large black stone in his nets, harder than obsidian. He still keeps it in a chest in the southwest corner of his study and gave me the key.",
            ),
            Stage("has:442:2", "Ho la Lacrima dei Mari.", "I have the Tear of the Seas."),
        ),
    ),
    Quest(
        "Gli stregoni", "The sorcerers", "has:442:4",
        listOf(
            Stage(
                "vardionEnclave|baneMet|vardionMet|gorgrondMet|berenMet",
                "Sulla Rupe del Demone, all'ombra del vulcano Morgaelin, c'è l'enclave degli Stregoni. Comandano il fuoco e tengono legato Pyros, il signore delle Fiamme. Il loro maestro è Malchir.",
                "On Daemon's Crag in the shadow of the volcano Morgaelin lies the enclave of the sorcerers. They command fire and keep Pyros, the Lord of Flame, bound. Their master is Malchir.",
            ),
            Stage(
                "baneHasAsked",
                "L'accolita Bane crede che l'accolito capo Vardion voglia uccidere il maestro. Mi farà da padrino se scopro per lei il Vero Nome di Vardion.",
                "The acolyte Bane believes that the Chief Acolyte Vardion plans to murder the master. She will become my sponsor if I find out Vardion's Truename for her.",
            ),
            Stage(
                "baneJoined & !vardionJoined",
                "Sono il novizio di Bane. Il mio Vero Nome è Daemion, il suo Sabriane. Devo conquistare la fiducia di Vardion e scoprire il suo Vero Nome.",
                "I am Bane's novice. My Truename is Daemion, hers is Sabriane. I am to win Vardion's trust and find out his Truename.",
            ),
            Stage(
                "vardionJoined & !baneJoined",
                "Sono il novizio di Vardion. Il mio Vero Nome è Daemion, il suo Morduin. Lui crede che Bane voglia uccidere a tradimento lui e il maestro. Devo scoprire il Vero Nome di lei.",
                "I am Vardion's novice. My Truename is Daemion, his is Morduin. He believes Bane means to murder him and the master from ambush. I am to find out her Truename.",
            ),
            Stage(
                "acolyteKilled=1",
                "Ho detto a Vardion il Vero Nome di Bane, e lui l'ha distrutta. Malchir mi ha accettato come novizio. Nella biblioteca dell'enclave posso imparare quello che uno stregone deve sapere.",
                "I told Vardion Bane's Truename, and he destroyed her. Malchir accepted me as a novice. In the library of the enclave I can learn what a sorcerer must know.",
            ),
            Stage(
                "acolyteKilled=2",
                "Ho detto a Bane il Vero Nome di Vardion, e lei l'ha distrutto. Malchir mi ha accettato come novizio. Nella biblioteca dell'enclave posso imparare quello che uno stregone deve sapere.",
                "I told Bane Vardion's Truename, and she destroyed him. Malchir accepted me as a novice. In the library of the enclave I can learn what a sorcerer must know.",
            ),
            Stage(
                "sponsorTest|keyOfTheAcolyte",
                "Prima prova: sul pentacolo del mio padrino devo incantare dei focus con gli incantesimi 'Flash', 'Freccia di Fuoco' e 'Sopportazione del Calore'.",
                "First test: at my sponsor's pentagram I must enchant foci with the spells 'Flash', 'Flame Bolt' and 'Endure Heat'.",
            ),
            Stage(
                "keyOfTheAcolyte",
                "Ho superato la prima prova e ho ricevuto la chiave dell'accolito: la capacità di entrare nella Fortezza di Ossidiana.",
                "I passed the first test and received the Key of the Acolyte: the ability to enter the Obsidian Fortress.",
            ),
            Stage(
                "arcadionMet",
                "Nella Fortezza di Ossidiana ho incontrato lo stregone demone Arcadion. Solo dopo aver superato le prove della fortezza potrò passare il cancello per le stanze sacre di Malchir.",
                "In the Obsidian Fortress I met the daemon sorcerer Arcadion. Only when I have passed the trials of the fortress may I go through the gate to Malchir's sacred chambers.",
            ),
            Stage(
                "goToInnerSanctum",
                "Ho superato le prove della Fortezza di Ossidiana. Malchir mi aspetta nelle sue stanze.",
                "I have passed the trials of the Obsidian Fortress. Malchir awaits me in his chambers.",
            ),
            Stage(
                "MalchirTest=6",
                "Ho superato la prova di Malchir. Per ultimo devo dimostrare il mio valore nel rito del fuoco, in cui gli stregoni invocano Pyros: portare una candela rossa, accenderla con un incantesimo, inginocchiarmi e dire 'In Sanct An Por'.",
                "I have passed Malchir's test. Last I must prove myself in the ritual of fire, in which the sorcerers call upon Pyros: bring a red candle, light it with a spell, kneel and speak 'In Sanct An Por'.",
            ),
            Stage(
                "has:442:4",
                "Ho preso la Lingua di Fiamma, con cui gli stregoni tengono legato Pyros.",
                "I have taken the Tongue of Flame, with which the sorcerers keep Pyros bound.",
            ),
        ),
    ),
)
