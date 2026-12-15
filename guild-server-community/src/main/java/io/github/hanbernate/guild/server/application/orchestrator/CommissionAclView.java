package io.github.hanbernate.guild.server.application.orchestrator;

import io.github.hanbernate.jsonbom.api.BomMapping;

/** JavaBean ACL shape used only inside the jsonbom query result. */
public class CommissionAclView {

    @BomMapping("owner")
    private String owner;

    @BomMapping("group")
    private String group;

    @BomMapping("other")
    private String other;

    public CommissionAclView() {
    }

    public CommissionAclView(String owner, String group, String other) {
        this.owner = owner;
        this.group = group;
        this.other = other;
    }

    public String getOwner() {
        return owner;
    }

    public void setOwner(String owner) {
        this.owner = owner;
    }

    public String getGroup() {
        return group;
    }

    public void setGroup(String group) {
        this.group = group;
    }

    public String getOther() {
        return other;
    }

    public void setOther(String other) {
        this.other = other;
    }
}
