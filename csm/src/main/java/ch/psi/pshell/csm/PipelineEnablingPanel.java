package ch.psi.pshell.csm;

import ch.psi.pshell.camserver.PipelineClient;
import ch.psi.pshell.camserver.ProxyClient;
import ch.psi.pshell.swing.MonitoredPanel;
import java.io.IOException;
import java.net.URI;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.swing.SwingUtilities;
import javax.swing.event.TableModelEvent;
import javax.swing.table.DefaultTableModel;
import org.apache.commons.lang3.tuple.Pair;

/**
 *
 */
public class PipelineEnablingPanel extends MonitoredPanel {

    final int INSTANCE_COLUMN = 0;
    final int ENABLED_COLUMN = 3;
    ProxyClient proxy;
    final DefaultTableModel model;
    volatile boolean updating = false;
    volatile boolean edited = false;
    final List<Boolean> enabled = new ArrayList<>();
    
    public PipelineEnablingPanel() {
        initComponents();
        model = (DefaultTableModel) table.getModel();
        table.getModel().addTableModelListener(e -> {
            if (e.getType() == TableModelEvent.UPDATE && e.getColumn() == ENABLED_COLUMN) {
                edited = true;
                updateButtons();
            }
        });    
    }
    
    
    public void setUrl(String url){
        setProxy(new ProxyClient(url));
    }
    
    public String getUrl(){
       if (proxy==null){
           return null;
       }
       return proxy.getUrl();
    }   
    
    public void setProxy(ProxyClient proxy){
        this.proxy = proxy;

    }
    
    public ProxyClient getProxy(){
       return proxy;
    }     
    
    void updateButtons(){
        if (!SwingUtilities.isEventDispatchThread()){
            SwingUtilities.invokeLater(()->{updateButtons();});
            return;
        }        
        buttonApply.setEnabled(!updating && edited && (enabled.size()>0) && changed());
    }
    
    Thread updateTable(){
        enabled.clear();
        var editor = table.getColumnModel().getColumn(ENABLED_COLUMN).getCellEditor();
        if (editor !=null){
            editor.cancelCellEditing();
        }
        Thread t = new Thread(()->{
            try {                
                Map<String, Object> config = proxy.getConfig();
                Map<String, Map<String, Object>> runningInstances = proxy.getInstances();
                Map<String, String> permanent = proxy.getPemanentInstances();
                PipelineClient client = new PipelineClient(getUrl());   
                Map<String, Boolean> enabling = client.getEnabling();
                
                for (var instance : runningInstances.keySet()){
                    try{
                        var instanceConfig = (Map<String, Object>) runningInstances.get(instance).get("config");
                        enabling.put(instance, (Boolean)instanceConfig.getOrDefault("output_enabled", true));
                    } catch (Exception ex){
                        Logger.getLogger(PipelineEnablingPanel.class.getName()).log(Level.WARNING, null, ex);
                    }    
                }
                
                SwingUtilities.invokeLater(()->{                                                
                    model.setNumRows(0);
                    Map<String, Pair<String, Integer>> servers = new HashMap<>();
                    try{
                        for (String server : config.keySet()){
                            List<String> instances =(List<String>) ((Map<String, Object>)(((Map<String, Object>)config).get(server))).getOrDefault("instances", new ArrayList<>());
                            String host = URI.create(server).getHost();                                
                            for (String instance: instances){
                                try{
                                    String[] tokens = instance.split(":", 2);
                                    if (tokens.length == 2){
                                        var name = tokens[0].trim();
                                        //Only manages unique pipelines with instance name == pipeline name:
                                        if (!name.isBlank() && permanent.getOrDefault(name, "").equals(name)){
                                            var port = Integer.valueOf(tokens[1].trim());                                        
                                            servers.put(name, Pair.of(host, port));
                                        }
                                    }
                                } catch (Exception ex){
                                    Logger.getLogger(PipelineEnablingPanel.class.getName()).log(Level.WARNING, null, ex);
                                }
                            }
                        }
                    } catch (Exception ex){
                        Logger.getLogger(PipelineEnablingPanel.class.getName()).log(Level.WARNING, null, ex);
                    }
                    List<String> pipelines = new ArrayList<>(servers.keySet());
                    Collections.sort(pipelines);
                    
                    
                    for (String instance : pipelines){
                        try{
                            var address = servers.get(instance);
                            var host = address.getLeft();
                            var port = address.getRight();
                            var enabled = enabling.getOrDefault(instance, true);                            
                            model.addRow(new Object[]{instance, host, port, enabled });                         
                            this.enabled.add(enabled);
                        } catch (Exception ex){
                            Logger.getLogger(PipelineEnablingPanel.class.getName()).log(Level.WARNING, null, ex);
                        }
                    }
                    updating = false;
                    updateButtons();        
                });
                
            } catch (IOException ex) {
                showException(ex);
            }
        }, "DBP Cameras Update");
        updating = true;
        t.start();
        updateButtons();
        return t;
    }    
        
    @Override
    protected void onShow(){
        updateTable();
    }
    
    
    boolean changed(){
        for (int i=0; i<model.getRowCount(); i++){
            if ((Boolean) model.getValueAt(i, ENABLED_COLUMN)!=enabled.get(i)){             
                return true;
            }
        }
        return false;
    }
    
    /**
     * This method is called from within the constructor to initialize the form.
     * WARNING: Do NOT modify this code. The content of this method is always
     * regenerated by the Form Editor.
     */
    @SuppressWarnings("unchecked")
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        jScrollPane1 = new javax.swing.JScrollPane();
        table = new javax.swing.JTable();
        buttonApply = new javax.swing.JButton();

        table.setAutoCreateRowSorter(true);
        table.setModel(new javax.swing.table.DefaultTableModel(
            new Object [][] {

            },
            new String [] {
                "Pipeline", "Server", "Port", "Enabled"
            }
        ) {
            Class[] types = new Class [] {
                java.lang.String.class, java.lang.String.class, java.lang.Integer.class, java.lang.Boolean.class
            };
            boolean[] canEdit = new boolean [] {
                false, false, false, true
            };

            public Class getColumnClass(int columnIndex) {
                return types [columnIndex];
            }

            public boolean isCellEditable(int rowIndex, int columnIndex) {
                return canEdit [columnIndex];
            }
        });
        table.getTableHeader().setReorderingAllowed(false);
        jScrollPane1.setViewportView(table);

        buttonApply.setText("Apply");
        buttonApply.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                buttonApplyActionPerformed(evt);
            }
        });

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(this);
        this.setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addContainerGap()
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(jScrollPane1, javax.swing.GroupLayout.PREFERRED_SIZE, 0, Short.MAX_VALUE)
                    .addGroup(layout.createSequentialGroup()
                        .addGap(0, 189, Short.MAX_VALUE)
                        .addComponent(buttonApply)
                        .addGap(0, 190, Short.MAX_VALUE)))
                .addContainerGap())
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addContainerGap()
                .addComponent(jScrollPane1, javax.swing.GroupLayout.DEFAULT_SIZE, 239, Short.MAX_VALUE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                .addComponent(buttonApply)
                .addContainerGap())
        );
    }// </editor-fold>//GEN-END:initComponents

    private void buttonApplyActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_buttonApplyActionPerformed
        try{
            updating = true;
            updateButtons();              
            PipelineClient client = new PipelineClient(getUrl());   
            for (int i=0; i<model.getRowCount(); i++){
               boolean enabled = (Boolean) model.getValueAt(i, ENABLED_COLUMN);
                if (enabled!=this.enabled.get(i)){
                    String pipeline = (String) model.getValueAt(i, INSTANCE_COLUMN);
                    Logger.getLogger(PipelineEnablingPanel.class.getName()).info("Setting pipeline " + pipeline + " enabled: " + enabled);
                    client.setConfigValue(pipeline, "output_enabled", enabled );
                    try{
                        client.setInstanceConfigValue(pipeline, "output_enabled", enabled );
                    } catch (Exception ex){
                        Logger.getLogger(PipelineEnablingPanel.class.getName()).log(Level.WARNING, null, ex);
                    }                    
                }
            }                        
        } catch (Exception ex){
            showException(ex);
        } finally {
            updateTable();            
        }
    }//GEN-LAST:event_buttonApplyActionPerformed


    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JButton buttonApply;
    private javax.swing.JScrollPane jScrollPane1;
    private javax.swing.JTable table;
    // End of variables declaration//GEN-END:variables
}
