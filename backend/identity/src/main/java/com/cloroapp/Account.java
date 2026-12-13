package com.cloroapp;

import jakarta.persistence.*;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

@Entity
@Table(name = "accounts")
class Account {
    @Id String id;
    String email;
    String displayName;
    String roleName;
    String farms;
    String passwordHash;
    boolean enabled = true;
    long sessionVersion;
    long requestUntil;
    long resetUntil;
    String resetHash;

    void revokeAccess() {
        sessionVersion++;
        requestUntil = resetUntil = 0;
        resetHash = null;
    }


    protected Account() {}

    Account(String id, String email, String displayName, String roleName, String farms, String passwordHash) {
        this.id = id;
        this.email = email;
        this.displayName = displayName;
        this.roleName = roleName;
        this.farms = farms;
        this.passwordHash = passwordHash;
    }
}

interface Accounts extends JpaRepository<Account, String> {
    @org.springframework.data.jpa.repository.Lock(LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select a from Account a where a.id = :id")
    Optional<Account> lock(String id);

    @org.springframework.data.jpa.repository.Lock(LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select a from Account a where a.email = :email")
    Optional<Account> lockEmail(String email);

    Optional<Account> findByEmail(String email);
}
