package com.cloroapp;

import jakarta.persistence.*;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

@Entity
@Table(name = "farms")
class Farm {
    @Id String id;
    String name;
    protected Farm() {}
    Farm(String id, String name) { this.id = id; this.name = name; }
}

@Entity
@Table(name = "barns")
class Barn {
    @Id String id;
    String name;
    @ManyToOne(optional = false) @JoinColumn(name = "farm") Farm farm;
    protected Barn() {}
    Barn(String id, String name, Farm farm) { this.id = id; this.name = name; this.farm = farm; }
}

@Entity
@Table(name = "points")
class Point {
    @Id String id;
    @ManyToOne(optional = false) Barn barn;
    String name;
    String location;
    String pointType;
    boolean active;
    protected Point() {}
    Point(String id, Barn barn) { this.id = id; this.barn = barn; this.active = true; }
}

@Entity
@Table(name = "records")
class Entry {
    @Id String id;
    String kind;
    @ManyToOne(optional = false) Point point;
    @ManyToOne Entry parent;
    long occurred;
    @Column(columnDefinition = "TEXT") String body;
    protected Entry() {}
    Entry(String id, String kind, Point point, Entry parent, long occurred, String body) {
        this.id = id;
        this.kind = kind;
        this.point = point;
        this.parent = parent;
        this.occurred = occurred;
        this.body = body;
    }
}

@Entity
@Table(name = "events")
class Event {
    @Id String id;
    String owner;
    String bodyHash;
    protected Event() {}
    Event(String id, String owner, String bodyHash) {
        this.id = id;
        this.owner = owner;
        this.bodyHash = bodyHash;
    }
}

interface Farms extends JpaRepository<Farm, String> {}
interface Barns extends JpaRepository<Barn, String> {}
interface Points extends JpaRepository<Point, String> {
    List<Point> findByBarnFarmIdInOrderById(List<String> ids);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Point p where p.id = :id")
    java.util.Optional<Point> lock(String id);
}
interface Entries extends JpaRepository<Entry, String> {
    List<Entry> findByPointBarnFarmIdInOrderByOccurred(List<String> ids);
    List<Entry> findByPointIdAndKindOrderByOccurredDescIdDesc(String point, String kind);
}
interface Events extends JpaRepository<Event, String> {}
