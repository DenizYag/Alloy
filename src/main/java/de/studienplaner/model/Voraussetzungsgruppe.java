package de.studienplaner.model;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.ManyToOne;

import java.util.ArrayList;
import java.util.List;

/**
 * Eine Gruppe verbindlicher Voraussetzungen eines Moduls: Innerhalb einer Gruppe gilt ODER (eines der Zielmodule genügt),
 * zwischen den Gruppen eines Moduls gilt UND. Die Zielmodule stehen in der Join-Tabelle {@code voraussetzung_ziel}.
 * Neue Tabellen, keine bestehenden Daten verändert.
 */
@Entity
public class Voraussetzungsgruppe {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "modul_id")
    private Modul modul;

    // Reihenfolge der Gruppen im Modul (1, 2, ...)
    private int nummer;

    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(name = "voraussetzung_ziel", joinColumns = @JoinColumn(name = "gruppe_id"),
            inverseJoinColumns = @JoinColumn(name = "ziel_modul_id"))
    private List<Modul> ziele = new ArrayList<>();

    protected Voraussetzungsgruppe() {
        // von JPA benötigt
    }

    public Voraussetzungsgruppe(Modul modul, int nummer, List<Modul> ziele) {
        this.modul = modul;
        this.nummer = nummer;
        this.ziele = new ArrayList<>(ziele);
    }

    public Long getId() { return id; }
    public Modul getModul() { return modul; }
    public int getNummer() { return nummer; }
    public List<Modul> getZiele() { return ziele; }
}
